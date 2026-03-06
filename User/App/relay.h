/**
 * @file relay.h
 * @brief 继电器 GPIO 控制
 *
 * 使用前须在 FSP Smart Configurator → Pins → Peripherals → Connectivity:IOPORT
 * 将下方定义的引脚配置为 Output Mode (Initial Output: Low)。
 */
#ifndef RELAY_H_
#define RELAY_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 继电器引脚定义（根据实际接线修改）===== */
#define RELAY_HEATER      BSP_IO_PORT_04_PIN_00   /* 热水器加热棒  */
#define RELAY_FAN         BSP_IO_PORT_04_PIN_01   /* 油烟机/风扇   */
#define RELAY_HUMIDIFIER  BSP_IO_PORT_04_PIN_02   /* 加湿器雾化片  */
#define RELAY_AC          BSP_IO_PORT_04_PIN_03   /* 空调风扇      */

/* 继电器有效电平（高电平有效=HIGH，低电平有效=LOW） */
#define RELAY_ON_LEVEL    BSP_IO_LEVEL_HIGH

void relay_init(void);
void relay_set(bsp_io_port_pin_t pin, uint8_t on);  /* on=1 开，on=0 关 */

#ifdef __cplusplus
}
#endif

#endif /* RELAY_H_ */
