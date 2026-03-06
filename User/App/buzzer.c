/**
 * @file buzzer.c
 * @brief 有源蜂鸣器驱动实现
 *
 * 使用方式（非阻塞，由调度器计数控制时长）：
 *   在 Scheduler.c 中维护 s_buzzer_off_cnt 计数器，
 *   Task_HardwareCtrl 每 50ms 减 1，到 0 时调用 buzzer_off()。
 *   需要蜂鸣时设置计数器并调用 buzzer_on()。
 */
#include "buzzer.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

/* ===== 初始化：确保蜂鸣器关闭 ===== */
void buzzer_init(void)
{
    R_IOPORT_PinWrite(&g_ioport_ctrl, BUZZER_PIN, BSP_IO_LEVEL_LOW);
}

/* ===== 开启蜂鸣器 ===== */
void buzzer_on(void)
{
    R_IOPORT_PinWrite(&g_ioport_ctrl, BUZZER_PIN, BSP_IO_LEVEL_HIGH);
}

/* ===== 关闭蜂鸣器 ===== */
void buzzer_off(void)
{
    R_IOPORT_PinWrite(&g_ioport_ctrl, BUZZER_PIN, BSP_IO_LEVEL_LOW);
}
