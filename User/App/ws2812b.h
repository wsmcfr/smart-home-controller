/**
 * @file ws2812b.h
 * @brief WS2812B RGB LED 灯带驱动（直接寄存器 bit-bang，200MHz RA6M5）
 *
 * 使用前须在 FSP 中将 WS2812_PIN_BIT 对应引脚配置为 Output GPIO。
 * 发送期间会关闭全局中断以保证时序，单次刷新约 (WS2812_LED_NUM × 30μs)。
 */
#ifndef WS2812B_H_
#define WS2812B_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 硬件配置（根据实际接线修改）===== */
#define WS2812_LED_NUM   30           /* 灯珠数量（1m / 30颗）         */
#define WS2812_PORT_REG  R_PORT4      /* 数据线所在 PORT 寄存器         */
#define WS2812_PIN_BIT   6U           /* PORT 中的位号（P406 → 6）      */

/* ===== LED 模式 ===== */
typedef enum {
    WS2812_OFF      = 0,
    WS2812_DAILY,        /* 日常：暖白  */
    WS2812_MOVIE,        /* 观影：暗红  */
    WS2812_PARTY,        /* 派对：彩虹流动 */
    WS2812_NIGHT,        /* 夜间：微蓝  */
    WS2812_FESTIVAL,     /* 节日：红绿交替 */
    WS2812_CUSTOM,       /* 自定义      */
} ws2812_mode_t;

void ws2812_init(void);
void ws2812_off(void);
void ws2812_set_all(uint8_t r, uint8_t g, uint8_t b, uint8_t brightness);
void ws2812_set_mode(ws2812_mode_t mode, uint8_t brightness);

/* 根据 led_mode 字符串设置对应模式 */
void ws2812_apply(const char *mode_str, uint8_t brightness, uint8_t led_on);

/* 设置自定义颜色（r/g/b 各 0-255），供 SetColor 命令调用 */
void ws2812_set_custom_color(uint8_t r, uint8_t g, uint8_t b);

#ifdef __cplusplus
}
#endif

#endif /* WS2812B_H_ */
