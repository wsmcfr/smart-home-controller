/**
 * @file fan.h
 * @brief TT 马达风扇调速（L298N 通道B，软件 PWM）
 *
 * ┌─────────────────────────────────────────────────────────┐
 * │  接线                                                    │
 * │  L298N 通道B         RA6M5                              │
 * │  IN3  ──→ 3.3V（固定高，风扇永远正转）                   │
 * │  IN4  ──→ GND（固定低）                                  │
 * │  ENB  ──→ P05_03（拔掉跳线帽）                           │
 * │  OUT3/OUT4 ──→ TT 马达两端                               │
 * ├─────────────────────────────────────────────────────────┤
 * │  FSP 配置：P05_03 → Output Mode，Initial Output: Low    │
 * └─────────────────────────────────────────────────────────┘
 *
 * 调速原理：对 ENB 输出 PWM，占空比决定转速
 *   速度 0 → 0%  （停止）
 *   速度 1 → 33% （低速）
 *   速度 2 → 66% （中速）
 *   速度 3 → 100%（全速）
 */
#ifndef FAN_H_
#define FAN_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== ENB 引脚（根据实际接线修改）===== */
#define FAN_ENB_PIN   BSP_IO_PORT_05_PIN_03

/**
 * @brief 设置风扇档位（0=关，1/2/3=低/中/高速）
 */
void fan_set_speed(uint8_t speed);

/**
 * @brief 在 SysTick_Handler(1ms) 中调用，输出 PWM 波形
 */
void fan_tick(void);

#ifdef __cplusplus
}
#endif

#endif /* FAN_H_ */
