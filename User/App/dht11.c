/**
 * @file dht11.c
 * @brief DHT11 / DHT22 单总线温湿度传感器驱动（RA6M5 FSP）
 *
 * 协议时序：
 *   1. 主机拉低 ≥18ms（起始信号）
 *   2. 主机释放引脚（切换输入），等待 DHT11 响应
 *   3. DHT11 拉低 80μs，再拉高 80μs（应答信号）
 *   4. 传输 40bit 数据，每 bit = 50μs 低 + (26μs='0' / 70μs='1') 高
 *   5. 校验：byte[4] == (byte[0]+byte[1]+byte[2]+byte[3]) & 0xFF
 */
#include "dht11.h"

/* ============================================================
 * FSP 外设句柄（在 hal_data.h 中由 Smart Configurator 生成）
 * ============================================================ */
extern ioport_instance_t const g_ioport;

/* ============================================================
 * 内部辅助宏
 * ============================================================ */
#define TIMEOUT_US   1000U   /* 单步等待超时（μs） */

/* 将引脚切换为推挽输出 */
static inline void pin_output(void)
{
    R_IOPORT_PinCfg(g_ioport.p_ctrl, DHT11_PIN,
                    IOPORT_CFG_PORT_DIRECTION_OUTPUT | IOPORT_CFG_DRIVE_MID);
}

/* 将引脚切换为高阻输入（模块板上已有 10kΩ 上拉） */
static inline void pin_input(void)
{
    R_IOPORT_PinCfg(g_ioport.p_ctrl, DHT11_PIN,
                    IOPORT_CFG_PORT_DIRECTION_INPUT);
}

/* 读取当前引脚电平 */
static inline bsp_io_level_t pin_get(void)
{
    bsp_io_level_t lv = BSP_IO_LEVEL_LOW;
    R_IOPORT_PinRead(g_ioport.p_ctrl, DHT11_PIN, &lv);
    return lv;
}

/* 等待引脚变为目标电平，超时返回 false */
static bool wait_level(bsp_io_level_t target, uint32_t timeout_us)
{
    for (uint32_t i = 0; i < timeout_us; i++)
    {
        if (pin_get() == target) return true;
        R_BSP_SoftwareDelay(1U, BSP_DELAY_UNITS_MICROSECONDS);
    }
    return false;
}

/* ============================================================
 * 读取一次 DHT11/DHT22 温湿度（阻塞约 25ms）
 * ============================================================ */
dht11_err_t dht11_read(float *temp, float *humi)
{
    uint8_t data[5] = {0};

    /* ------- Step 1：主机起始信号（拉低 20ms）------- */
    pin_output();
    R_IOPORT_PinWrite(g_ioport.p_ctrl, DHT11_PIN, BSP_IO_LEVEL_LOW);
    R_BSP_SoftwareDelay(20U, BSP_DELAY_UNITS_MILLISECONDS);

    /* ------- Step 2：主机释放，等待 DHT11 应答 ------- */
    pin_input();
    R_BSP_SoftwareDelay(30U, BSP_DELAY_UNITS_MICROSECONDS);

    /* DHT11 应答：拉低 80μs */
    if (!wait_level(BSP_IO_LEVEL_LOW, TIMEOUT_US)) return DHT11_ERR_TIMEOUT;
    if (!wait_level(BSP_IO_LEVEL_HIGH, TIMEOUT_US)) return DHT11_ERR_TIMEOUT;
    /* DHT11 应答：拉高 80μs */
    if (!wait_level(BSP_IO_LEVEL_LOW, TIMEOUT_US)) return DHT11_ERR_TIMEOUT;

    /* ------- Step 3：接收 40bit 数据 ------- */
    for (int i = 0; i < 40; i++)
    {
        /* 每 bit 先有约 50μs 低电平 */
        if (!wait_level(BSP_IO_LEVEL_HIGH, TIMEOUT_US)) return DHT11_ERR_TIMEOUT;

        /* 高电平持续时间决定 '0' 或 '1'：
         *   等待 40μs：若此时仍为高 → bit = 1，否则 bit = 0 */
        R_BSP_SoftwareDelay(40U, BSP_DELAY_UNITS_MICROSECONDS);

        data[i / 8] <<= 1;
        if (pin_get() == BSP_IO_LEVEL_HIGH)
        {
            data[i / 8] |= 0x01;
        }

        /* 等待高电平结束（进入下一 bit 的低电平） */
        if (!wait_level(BSP_IO_LEVEL_LOW, TIMEOUT_US)) return DHT11_ERR_TIMEOUT;
    }

    /* ------- Step 4：校验和 ------- */
    uint8_t chk = (uint8_t)(data[0] + data[1] + data[2] + data[3]);
    if (chk != data[4]) return DHT11_ERR_CHECKSUM;

    /* ------- Step 5：解析数据 ------- */
    /*
     * DHT11：
     *   data[0] = 湿度整数，data[1] = 湿度小数（通常为 0）
     *   data[2] = 温度整数，data[3] = 温度小数（通常为 0）
     *
     * DHT22：
     *   (data[0]<<8 | data[1]) / 10.0f = 湿度
     *   (data[2]<<8 | data[3]) / 10.0f = 温度（bit15=1 表示负温）
     */
#ifdef USE_DHT22
    *humi = (float)((data[0] << 8) | data[1]) / 10.0f;
    uint16_t raw_temp = (uint16_t)(((data[2] & 0x7F) << 8) | data[3]);
    *temp = (float)raw_temp / 10.0f;
    if (data[2] & 0x80) *temp = -(*temp);   /* 负温度 */
#else
    /* DHT11 */
    *humi = (float)data[0] + (float)data[1] * 0.1f;
    *temp = (float)data[2] + (float)data[3] * 0.1f;
#endif

    /* 恢复引脚为高（空闲态） */
    pin_output();
    R_IOPORT_PinWrite(g_ioport.p_ctrl, DHT11_PIN, BSP_IO_LEVEL_HIGH);

    return DHT11_OK;
}
