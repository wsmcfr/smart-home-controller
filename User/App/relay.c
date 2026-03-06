/**
 * @file relay.c
 * @brief 继电器 GPIO 控制实现
 */
#include "relay.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

/* ===== 初始化：全部继电器断开 ===== */
void relay_init(void)
{
    relay_set(RELAY_HEATER,     0);
    relay_set(RELAY_FAN,        0);
    relay_set(RELAY_HUMIDIFIER, 0);
    relay_set(RELAY_AC,         0);
}

/* ===== 设置单个继电器 ===== */
void relay_set(bsp_io_port_pin_t pin, uint8_t on)
{
    bsp_io_level_t level;
    if (on)
        level = RELAY_ON_LEVEL;
    else
        level = (RELAY_ON_LEVEL == BSP_IO_LEVEL_HIGH) ? BSP_IO_LEVEL_LOW : BSP_IO_LEVEL_HIGH;

    R_IOPORT_PinWrite(&g_ioport_ctrl, pin, level);
}
