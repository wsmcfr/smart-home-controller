/**
 * @file buzzer.h
 * @brief 有源蜂鸣器驱动（GPIO 高电平触发）
 *
 * 接线：
 *   蜂鸣器 S  ──→ BUZZER_PIN（GPIO 输出，高电平鸣响）
 *   蜂鸣器 -  ──→ GND
 *   蜂鸣器 +  ──→ 3.3V 或 5V（根据蜂鸣器规格）
 *
 * FSP 配置：
 *   在 Smart Configurator → Pins → Peripherals → Connectivity:IOPORT
 *   将 BUZZER_PIN 对应引脚配置为 Output Mode (Initial Output: Low)
 */
#ifndef BUZZER_H_
#define BUZZER_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 蜂鸣器引脚（根据实际接线修改）===== */
#define BUZZER_PIN    BSP_IO_PORT_04_PIN_04   /* 示例：P04_04，请按实际接线修改 */

/* ===== API ===== */
void buzzer_init(void);   /* 初始化：确保蜂鸣器处于关闭状态 */
void buzzer_on(void);     /* 开启蜂鸣 */
void buzzer_off(void);    /* 停止蜂鸣 */

#ifdef __cplusplus
}
#endif

#endif /* BUZZER_H_ */
