/**
 * @file servo.h
 * @brief SG90 舵机软件 PWM 控制
 *
 * 实现原理：利用 1ms SysTick 产生 50Hz（20ms 周期）PWM 信号
 *   - 1ms 高电平脉宽 → 0°  （关门/关窗）
 *   - 2ms 高电平脉宽 → 180°（开门/开窗）
 *
 * 使用方法：
 *   1. 在 hal_entry.c 的 SysTick_Handler 中调用 servo_tick()
 *   2. 在 System_Init 中调用 servo_init()
 *   3. 任务中调用 servo_set_door() / servo_set_window()
 *
 * 注意：信号线引脚须在 FSP 中配置为 Output GPIO。
 */
#ifndef SERVO_H_
#define SERVO_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 引脚定义（根据实际接线修改）===== */
#define SERVO_DOOR_PIN    BSP_IO_PORT_04_PIN_04   /* 门舵机信号线   */
#define SERVO_WINDOW_PIN  BSP_IO_PORT_04_PIN_05   /* 窗户舵机信号线 */

/* 脉宽配置（单位 ms，对应 SysTick tick 数）*/
#define SERVO_PULSE_CLOSE  1U    /* 1ms → 0°  关 */
#define SERVO_PULSE_OPEN   2U    /* 2ms → 180° 开 */
#define SERVO_PERIOD      20U    /* 20ms PWM 周期 */

void servo_init(void);
void servo_set_door(uint8_t open);    /* open=1 开，open=0 关 */
void servo_set_window(uint8_t open);  /* open=1 开，open=0 关 */
void servo_tick(void);                /* 在 SysTick_Handler(1ms) 中调用 */

#ifdef __cplusplus
}
#endif

#endif /* SERVO_H_ */
