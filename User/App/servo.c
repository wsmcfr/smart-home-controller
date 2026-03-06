/**
 * @file servo.c
 * @brief SG90 舵机软件 PWM 实现
 */
#include "servo.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

static volatile uint8_t g_door_pulse   = SERVO_PULSE_CLOSE;
static volatile uint8_t g_window_pulse = SERVO_PULSE_CLOSE;
static volatile uint8_t g_pwm_cnt      = 0;

/* ===== 初始化 ===== */
void servo_init(void)
{
    g_door_pulse   = SERVO_PULSE_CLOSE;
    g_window_pulse = SERVO_PULSE_CLOSE;
    g_pwm_cnt      = 0;
}

/* ===== 设置门舵机 ===== */
void servo_set_door(uint8_t open)
{
    g_door_pulse = open ? SERVO_PULSE_OPEN : SERVO_PULSE_CLOSE;
}

/* ===== 设置窗户舵机 ===== */
void servo_set_window(uint8_t open)
{
    g_window_pulse = open ? SERVO_PULSE_OPEN : SERVO_PULSE_CLOSE;
}

/* ===== 每 1ms 在 SysTick_Handler 中调用 ===== */
void servo_tick(void)
{
    g_pwm_cnt++;
    if (g_pwm_cnt >= SERVO_PERIOD) g_pwm_cnt = 0;

    /* 门舵机：在脉宽时间内拉高，其余拉低 */
    R_IOPORT_PinWrite(&g_ioport_ctrl, SERVO_DOOR_PIN,
                      (g_pwm_cnt < g_door_pulse) ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);

    /* 窗户舵机 */
    R_IOPORT_PinWrite(&g_ioport_ctrl, SERVO_WINDOW_PIN,
                      (g_pwm_cnt < g_window_pulse) ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
}
