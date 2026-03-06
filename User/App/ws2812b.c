/**
 * @file ws2812b.c
 * @brief WS2812B bit-bang 驱动
 *
 * 时序（WS2812B 规格）：
 *   T0H = 0.4μs, T0L = 0.85μs
 *   T1H = 0.8μs, T1L = 0.45μs
 *   RESET > 50μs（低电平）
 *
 * 在 200MHz RA6M5 上，每个 __NOP() ≈ 5ns。
 * 使用 optimize("O0") 防止循环被优化，同时关闭全局中断保证时序。
 * 如时序不准确（LED 颜色异常），请微调 ws2812_send_bit_0/1 中的延时值。
 */
#include "ws2812b.h"
#include <string.h>

/* 直接端口写宏（寄存器级，速度快）*/
#define WS2812_HIGH()  (WS2812_PORT_REG->PODR |=  (uint16_t)(1U << WS2812_PIN_BIT))
#define WS2812_LOW()   (WS2812_PORT_REG->PODR &= ~(uint16_t)(1U << WS2812_PIN_BIT))

/* ===== 精确延时（O0 禁止优化）===== */
/* 每次循环约 5 cycles(25ns) at 200MHz + O0               */
/* T0H=400ns→n=16, T0L=850ns→n=34, T1H=800ns→n=32, T1L=450ns→n=18 */
static void __attribute__((noinline, optnone)) nop_delay(volatile uint32_t n)
{
    while (n--) { __NOP(); }
}

/* ===== 发送 1 bit ===== */
static void __attribute__((noinline, optnone)) ws2812_send_bit_1(void)
{
    WS2812_HIGH();
    nop_delay(32);   /* T1H ≈ 800ns */
    WS2812_LOW();
    nop_delay(18);   /* T1L ≈ 450ns */
}

static void __attribute__((noinline, optnone)) ws2812_send_bit_0(void)
{
    WS2812_HIGH();
    nop_delay(16);   /* T0H ≈ 400ns */
    WS2812_LOW();
    nop_delay(34);   /* T0L ≈ 850ns */
}

/* ===== 发送 1 字节（MSB 先）===== */
static void ws2812_send_byte(uint8_t byte)
{
    for (int8_t i = 7; i >= 0; i--)
    {
        if (byte & (1U << i))
            ws2812_send_bit_1();
        else
            ws2812_send_bit_0();
    }
}

/* ===== 自定义颜色存储（SetColor 命令写入，CUSTOM 模式读取）===== */
static uint8_t s_custom_r = 255U;
static uint8_t s_custom_g = 220U;
static uint8_t s_custom_b = 100U;

void ws2812_set_custom_color(uint8_t r, uint8_t g, uint8_t b)
{
    s_custom_r = r;
    s_custom_g = g;
    s_custom_b = b;
}

/* ===== 亮度缩放（0-100 → 0-255）===== */
static uint8_t scale(uint8_t val, uint8_t brightness)
{
    return (uint8_t)((uint32_t)val * brightness / 100U);
}

/* ===== 发送全部 LED 数据 ===== */
/* WS2812B 顺序：G R B */
static void ws2812_flush(uint8_t r, uint8_t g, uint8_t b)
{
    __disable_irq();                        /* 关中断保证时序 */
    for (uint16_t i = 0; i < WS2812_LED_NUM; i++)
    {
        ws2812_send_byte(g);
        ws2812_send_byte(r);
        ws2812_send_byte(b);
    }
    WS2812_LOW();
    __enable_irq();

    /* RESET 脉冲 >50μs（重新开启中断后延时，不影响时序）*/
    R_BSP_SoftwareDelay(80U, BSP_DELAY_UNITS_MICROSECONDS);
}

/* ===== 发送不同颜色的灯带（用于派对/节日模式）===== */
static void ws2812_flush_buf(const uint8_t (*buf)[3])
{
    __disable_irq();
    for (uint16_t i = 0; i < WS2812_LED_NUM; i++)
    {
        ws2812_send_byte(buf[i][1]);   /* G */
        ws2812_send_byte(buf[i][0]);   /* R */
        ws2812_send_byte(buf[i][2]);   /* B */
    }
    WS2812_LOW();
    __enable_irq();
    R_BSP_SoftwareDelay(80U, BSP_DELAY_UNITS_MICROSECONDS);
}

/* ===== 公开 API ===== */

void ws2812_init(void)
{
    WS2812_LOW();
    R_BSP_SoftwareDelay(100U, BSP_DELAY_UNITS_MICROSECONDS);
}

void ws2812_off(void)
{
    ws2812_flush(0, 0, 0);
}

void ws2812_set_all(uint8_t r, uint8_t g, uint8_t b, uint8_t brightness)
{
    ws2812_flush(scale(r, brightness), scale(g, brightness), scale(b, brightness));
}

void ws2812_set_mode(ws2812_mode_t mode, uint8_t brightness)
{
    /* 派对模式：彩虹流动（每次调用推进一色相）*/
    static uint8_t party_hue = 0;

    switch (mode)
    {
        case WS2812_OFF:
            ws2812_flush(0, 0, 0);
            break;

        case WS2812_DAILY:                              /* 暖白 */
            ws2812_flush(scale(255, brightness),
                         scale(200, brightness),
                         scale(80,  brightness));
            break;

        case WS2812_MOVIE:                              /* 暗红（观影氛围）*/
            ws2812_flush(scale(120, brightness), 0, 0);
            break;

        case WS2812_NIGHT:                              /* 微蓝 */
            ws2812_flush(0, 0, scale(40, brightness));
            break;

        case WS2812_PARTY:                              /* 彩虹流动 */
        {
            static uint8_t buf[WS2812_LED_NUM][3];
            uint8_t hue = party_hue;
            for (uint16_t i = 0; i < WS2812_LED_NUM; i++)
            {
                /* 简化 HSV→RGB：每 60° 一段 */
                uint8_t seg = hue / 43U;           /* 0-5 */
                uint8_t frac = (uint8_t)(hue % 43U * 6U);
                uint8_t bri = scale(255, brightness);
                switch (seg)
                {
                    case 0: buf[i][0]=bri;        buf[i][1]=frac;       buf[i][2]=0;   break;
                    case 1: buf[i][0]=255U-frac;  buf[i][1]=bri;        buf[i][2]=0;   break;
                    case 2: buf[i][0]=0;           buf[i][1]=bri;        buf[i][2]=frac; break;
                    case 3: buf[i][0]=0;           buf[i][1]=255U-frac;  buf[i][2]=bri; break;
                    case 4: buf[i][0]=frac;        buf[i][1]=0;          buf[i][2]=bri; break;
                    default:buf[i][0]=bri;         buf[i][1]=0;          buf[i][2]=255U-frac; break;
                }
                hue += 8U;  /* 相邻灯偏移 8/256 色相 */
            }
            party_hue += 4U;   /* 每次刷新整体推进 */
            ws2812_flush_buf(buf);
            break;
        }

        case WS2812_FESTIVAL:                           /* 红绿交替 */
        {
            static uint8_t buf[WS2812_LED_NUM][3];
            for (uint16_t i = 0; i < WS2812_LED_NUM; i++)
            {
                if (i & 1U) { buf[i][0]=scale(255,brightness); buf[i][1]=0;                     buf[i][2]=0; }
                else         { buf[i][0]=0;                     buf[i][1]=scale(255,brightness); buf[i][2]=0; }
            }
            ws2812_flush_buf(buf);
            break;
        }

        case WS2812_CUSTOM:                             /* 修复1：使用 SetColor 设置的自定义 RGB */
        default:
            ws2812_flush(scale(s_custom_r, brightness),
                         scale(s_custom_g, brightness),
                         scale(s_custom_b, brightness));
            break;
    }
}

/* ===== 根据 led_mode 字符串自动选择模式 ===== */
void ws2812_apply(const char *mode_str, uint8_t brightness, uint8_t led_on)
{
    if (!led_on) { ws2812_off(); return; }

    if      (strcmp(mode_str, "movie")    == 0) ws2812_set_mode(WS2812_MOVIE,    brightness);
    else if (strcmp(mode_str, "party")    == 0) ws2812_set_mode(WS2812_PARTY,    brightness);
    else if (strcmp(mode_str, "night")    == 0) ws2812_set_mode(WS2812_NIGHT,    brightness);
    else if (strcmp(mode_str, "festival") == 0) ws2812_set_mode(WS2812_FESTIVAL, brightness);
    else if (strcmp(mode_str, "custom")   == 0) ws2812_set_mode(WS2812_CUSTOM,   brightness);
    /* 修复3：会客模式（guest）→ 明亮冷白，亮度最大 */
    else if (strcmp(mode_str, "guest")    == 0) ws2812_flush(scale(240, brightness),
                                                              scale(240, brightness),
                                                              scale(255, brightness));
    else                                         ws2812_set_mode(WS2812_DAILY,    brightness);
}
