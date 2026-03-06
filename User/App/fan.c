/**
 * @file fan.c
 * @brief TT 马达风扇调速实现
 */
#include "fan.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

/* 当前档位（0-3）*/
static volatile uint8_t g_fan_speed = 0;

/* PWM 计数器，20ms 一个周期（与舵机同周期，共用 1ms 节拍）*/
static volatile uint8_t g_fan_cnt = 0;

/* 各档位在 20ms 内输出 HIGH 的毫秒数（占空比）
 * 0档:  0ms → 0%
 * 1档:  7ms → 35%（低速）
 * 2档: 13ms → 65%（中速）
 * 3档: 20ms → 100%（全速）*/
static const uint8_t FAN_DUTY[4] = {0U, 7U, 13U, 20U};

void fan_set_speed(uint8_t speed)
{
    if (speed > 3U) speed = 3U;
    g_fan_speed = speed;
}

void fan_tick(void)
{
    g_fan_cnt++;
    if (g_fan_cnt >= 20U) g_fan_cnt = 0U;

    uint8_t duty = FAN_DUTY[g_fan_speed];

    R_IOPORT_PinWrite(&g_ioport_ctrl, FAN_ENB_PIN,
                      (g_fan_cnt < duty) ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
}
