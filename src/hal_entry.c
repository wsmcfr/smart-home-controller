#include "hal_data.h"
#include "User/Scheduler.h"
#include "User/App/servo.h"
#include "User/App/curtain.h"
#include "User/App/fan.h"

/* ===================================================
 * 全局 1ms Tick（SysTick 每 1ms 触发一次中断）
 * =================================================== */
volatile uint32_t g_tick_ms = 0;

/* SysTick 中断处理函数 */
void SysTick_Handler(void)
{
    g_tick_ms++;
    servo_tick();    /* 软件 PWM：每 1ms 刷新舵机信号线电平 */
    curtain_tick();  /* 窗帘电机自动停止倒计时 */
    fan_tick();      /* 软件 PWM：每 1ms 刷新风扇 ENB 电平（调速）*/
}

/* ===================================================
 * hal_entry：主入口
 * =================================================== */
void hal_entry(void)
{
    /* FSP 外设初始化（IOPORT 等） */
    g_hal_init();

    /* 配置 SysTick 为 1ms 中断
     * SystemCoreClock 由 FSP 启动时设置（RA6M5 默认 200MHz） */
    SysTick_Config(SystemCoreClock / 1000U);

    /* 系统初始化：打开 UART、初始化外设驱动、初始化调度器 */
    System_Init();

    /* 主循环：只跑调度器 */
    while (1)
    {
        Scheduler_Run();
    }
}
