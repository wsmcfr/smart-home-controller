/**
 * @file curtain.c
 * @brief 窗帘 DC 电机控制实现
 */
#include "curtain.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

volatile uint8_t g_curtain_is_open = 0;      /* 当前窗帘状态（供上报）*/

static volatile uint32_t g_curtain_timer = 0; /* 倒计时（ms），0=电机已停 */
static volatile uint8_t  g_last_cmd      = 0xFF; /* 上次命令，0xFF=未初始化 */

/* ===== 内部：直接写引脚 ===== */
static void motor_set(uint8_t in1, uint8_t in2)
{
    R_IOPORT_PinWrite(&g_ioport_ctrl, CURTAIN_IN1_PIN,
                      in1 ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
    R_IOPORT_PinWrite(&g_ioport_ctrl, CURTAIN_IN2_PIN,
                      in2 ? BSP_IO_LEVEL_HIGH : BSP_IO_LEVEL_LOW);
}

/* ===== 初始化 ===== */
void curtain_init(void)
{
    g_last_cmd       = 0xFF;
    g_curtain_is_open = 0;
    g_curtain_timer  = 0;
    motor_set(0, 0);
}

/* ===== 根据目标状态驱动电机（检测状态变化）===== */
void curtain_apply(uint8_t open)
{
    if (open == g_last_cmd) return;   /* 状态未变，不重复启动 */
    g_last_cmd = open;

    if (open)
    {
        /* 开帘：IN1=1 IN2=0，正转 */
        g_curtain_is_open = 1;
        motor_set(1, 0);
    }
    else
    {
        /* 关帘：IN1=0 IN2=1，反转 */
        g_curtain_is_open = 0;
        motor_set(0, 1);
    }
    g_curtain_timer = CURTAIN_RUN_MS;   /* 启动倒计时 */
}

/* ===== 立即停止 ===== */
void curtain_stop(void)
{
    g_curtain_timer = 0;
    motor_set(0, 0);
}

/* ===== 每 1ms 在 SysTick_Handler 中调用 ===== */
void curtain_tick(void)
{
    if (g_curtain_timer > 0)
    {
        g_curtain_timer--;
        if (g_curtain_timer == 0)
            motor_set(0, 0);   /* 到时自动停止 */
    }
}
