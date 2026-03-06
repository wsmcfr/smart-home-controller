#include "Scheduler.h"
#include "App/uart_esp.h"
#include "App/relay.h"
#include "App/servo.h"
#include "App/ws2812b.h"
#include "App/curtain.h"
#include "App/fan.h"
#include "App/rain_sensor.h"
#include "App/dht11.h"
#include "App/ds18b20.h"
#include "App/fingerprint.h"
#include "App/buzzer.h"

/* ===================================================
 * 任务函数前置声明
 * =================================================== */
static void Task_EspProcess(void);
static void Task_EspReport(void);
static void Task_HardwareCtrl(void);
static void Task_Fingerprint(void);

/* ===================================================
 * 传感器读数缓存（每次任务更新后供上报使用）
 * =================================================== */
static float   s_temp       = 25.0f;   /* DHT11 室温 */
static float   s_humi       = 60.0f;   /* DHT11 湿度 */
static float   s_water      = 30.0f;   /* DS18B20 水温 */
static float   s_heater_cur = 25.0f;   /* 加热管当前温度（用水温近似） */
static uint8_t s_rain       = 0;       /* 雨滴传感器读数 */

/* 指纹开门自动关门倒计时（单位：Task_HardwareCtrl 执行次数，50ms/次）
 * 0 = 不计时；> 0 则每次 Task_HardwareCtrl 调用减 1，减到 0 时关门 */
#define DOOR_AUTO_CLOSE_TICKS  100U    /* 100 × 50ms = 5 秒后自动关门 */
static uint32_t s_door_close_cnt = 0;

/* 蜂鸣器非阻塞定时（单位：Task_HardwareCtrl 执行次数，50ms/次）
 * 0 = 不鸣响；> 0 则每次减 1，减到 0 时关闭蜂鸣器 */
#define BUZZER_FAIL_TICKS   6U         /* 6 × 50ms = 300ms 短鸣一次 */
static uint32_t s_buzzer_off_cnt = 0;

/* 修复2：用户手动锁标志
 * APP 明确发 off 命令后置 1，阻止自动逻辑重新开启；
 * APP 再次发 on 命令时清 0，恢复自动逻辑。 */
static uint8_t s_ac_manual_off         = 0;
static uint8_t s_humidifier_manual_off = 0;

/* 上报当前全部属性到华为云（复用，避免代码重复）*/
static void do_report(void)
{
    uart_esp_report_all(s_temp, s_humi, s_water, s_heater_cur, s_rain);
    g_cmd_dirty = false;
}

/* ===================================================
 * 任务表（修改周期只需改 current_time，单位 ms）
 * =================================================== */
task_t Scheduler_Task[] =
{
    /* 任务函数          周期(ms)  上次运行时间 */
    {Task_EspProcess,   20,       0},   /* 每 20ms 读一次串口缓冲 */
    {Task_HardwareCtrl, 50,       0},   /* 每 50ms 刷新一次硬件状态 */
    {Task_EspReport,    5000,     0},   /* 每 5s  上报一次传感器数据 */
    {Task_Fingerprint,  200,      0},   /* 每 200ms 检测一次指纹 */
};

static uint8_t Task_Num;

/* ===================================================
 * 调度器初始化
 * =================================================== */
static void Scheduler_Init(void)
{
    Task_Num = sizeof(Scheduler_Task) / sizeof(task_t);
    uint32_t now = g_tick_ms;
    for (uint8_t i = 0; i < Task_Num; i++)
    {
        Scheduler_Task[i].last_time = now;
    }
}

/* ===================================================
 * 调度器主循环（在 while(1) 中调用）
 * =================================================== */
void Scheduler_Run(void)
{
    for (uint8_t i = 0; i < Task_Num; i++)
    {
        uint32_t now = g_tick_ms;

        if (now - Scheduler_Task[i].last_time >= Scheduler_Task[i].current_time)
        {
            Scheduler_Task[i].last_time += Scheduler_Task[i].current_time;
            Scheduler_Task[i].task();
        }
    }
}

/* ===================================================
 * 系统初始化
 * =================================================== */
void System_Init(void)
{
    uart_esp_init();    /* 打开与 ESP8266 之间的串口（SCI2） */
    relay_init();       /* 继电器全部断开 */
    ws2812_init();      /* WS2812B 数据线拉低 */
    servo_init();       /* 舵机复位 */
    curtain_init();     /* 窗帘电机停止 */
    fp_init();          /* 指纹模块串口（SCI3）初始化 */
    buzzer_init();      /* 蜂鸣器引脚初始化为低电平（静默）*/
    /* DHT11/DS18B20/rain_sensor 只需 GPIO 已在 FSP 中配置，无需额外 init */
    Scheduler_Init();
}

/* ===================================================
 * 具体任务实现
 * =================================================== */

/* -------------------------------------------------------
 * 任务1：处理 ESP8266 发来的命令（每 20ms）
 * 收到新命令后立即上报，避免 APP 轮询读到旧影子数据
 * ------------------------------------------------------- */
static void Task_EspProcess(void)
{
    /* 修复2：记录解析前的状态，检测用户是否手动关闭设备 */
    uint8_t old_ac_on   = g_cmd.ac_on;
    uint8_t old_humi_on = g_cmd.humidifier_on;

    uart_esp_process();

    if (g_cmd_dirty)
    {
        /* 用户明确关闭 → 设置手动锁，阻止自动逻辑重新打开 */
        if (old_ac_on   && !g_cmd.ac_on)         s_ac_manual_off         = 1;
        if (!old_ac_on  && g_cmd.ac_on)           s_ac_manual_off         = 0;
        if (old_humi_on && !g_cmd.humidifier_on)  s_humidifier_manual_off = 1;
        if (!old_humi_on && g_cmd.humidifier_on)  s_humidifier_manual_off = 0;

        do_report();
        /* 重置 5s 上报定时器，防止刚上报完马上又触发周期上报 */
        Scheduler_Task[2].last_time = g_tick_ms;
    }
}

/* -------------------------------------------------------
 * 任务2：根据 g_cmd 控制硬件（每 50ms）
 * ------------------------------------------------------- */
static void Task_HardwareCtrl(void)
{
    /* ----- WS2812B LED 灯带 ----- */
    ws2812_apply(g_cmd.led_mode, g_cmd.led_brightness, g_cmd.led_on);

    /* ----- 继电器 ----- */
    relay_set(RELAY_HEATER,     g_cmd.heater_on);
    relay_set(RELAY_HUMIDIFIER, g_cmd.humidifier_on);
    relay_set(RELAY_AC,         g_cmd.ac_on);   /* TEC1-12705 制冷片 */

    /* ----- 风扇：L298N 软件 PWM 调速（fan_tick 在 SysTick 中执行）----- */
    fan_set_speed(g_cmd.fan_speed);

    /* ----- 舵机（servo_tick 在 SysTick_Handler 中执行，此处只更新目标角度）----- */
    /* 门：自动关门倒计时（由指纹识别开门时启动，5s 后自动关） */
    if (s_door_close_cnt > 0)
    {
        s_door_close_cnt--;
        if (s_door_close_cnt == 0 && g_cmd.door_open)
        {
            g_cmd.door_open = 0;   /* 5s 后自动关门 */
            g_cmd_dirty = true;    /* 上报门已关 */
        }
    }
    servo_set_door(g_cmd.door_open);
    servo_set_window(g_cmd.window_open);

    /* ----- 窗帘 DC 电机（检测状态变化，变化时驱动电机，4s 后自动停）----- */
    curtain_apply(g_cmd.curtain_open);

    /* ----- 蜂鸣器非阻塞计时（指纹识别失败时触发，300ms 后自动关闭）----- */
    if (s_buzzer_off_cnt > 0)
    {
        s_buzzer_off_cnt--;
        if (s_buzzer_off_cnt == 0)
        {
            buzzer_off();
        }
    }

    /* ----- 雨滴传感器：检测到雨水自动关窗 ----- */
    uint8_t rain_now = rain_sensor_read();
    if (rain_now != s_rain)
    {
        s_rain = rain_now;
        if (rain_now && g_cmd.window_open)
        {
            g_cmd.window_open = 0;   /* 自动关窗 */
        }
        g_cmd_dirty = true;          /* 雨水状态变化立即上报 */
    }
}

/* -------------------------------------------------------
 * 任务3：周期上报全部云端属性（每 5s）
 * 传感器值使用文件作用域的 s_xxx 变量，与立即上报共享
 * ------------------------------------------------------- */
static void Task_EspReport(void)
{
    /* ----- DHT11：读取室温 & 湿度（阻塞约 25ms，在 5s 周期内可接受）----- */
    {
        float t = s_temp, h = s_humi;
        if (dht11_read(&t, &h) == DHT11_OK)
        {
            s_temp = t;
            s_humi = h;
        }
        /* 读取失败时保留上次值，不更新 */
    }

    /* ----- DS18B20：读取水温（阻塞约 750ms，在 5s 周期内可接受）----- */
    {
        float w = s_water;
        if (ds18b20_read(&w) == DS18B20_OK)
        {
            s_water      = w;
            s_heater_cur = w;   /* 用水温近似加热管当前温度 */
        }
    }

    /* ===== 自动逻辑 ===== */

    /* 修复2：温度 >25°C 自动开空调，但用户手动关了则不强制打开 */
    if (s_temp > 25.0f && !g_cmd.ac_on && !s_ac_manual_off)
    {
        g_cmd.ac_on = 1;
        g_cmd_dirty = true;
    }

    /* 修复2：湿度 <70% 自动开加湿器，但用户手动关了则不强制打开 */
    if (s_humi < 70.0f && !g_cmd.humidifier_on && !s_humidifier_manual_off)
    {
        g_cmd.humidifier_on = 1;
        g_cmd_dirty = true;
    }

    /* 热水器超温自动断电：水温达到目标温度时自动关闭加热棒 */
    if (g_cmd.heater_on && s_water >= g_cmd.heater_target_temp)
    {
        g_cmd.heater_on = 0;
        g_cmd_dirty = true;
    }

    /* 修复7：删除冗余的雨水读取（Task_HardwareCtrl 每 50ms 已处理，s_rain 已是最新值）*/

    do_report();
}

/* -------------------------------------------------------
 * 任务4：指纹录入 / 识别（每 200ms 执行一步）
 *
 * 优先级：录入 > 识别
 *   - APP 发 EnrollFP 命令 → 开始录入流程（需按指 5 次）
 *   - 录入成功 → 上报 fp_enroll_step=5, fp_enrolling=false
 *   - 未录入时持续尝试识别 → 识别成功则开门
 * ------------------------------------------------------- */
static void Task_Fingerprint(void)
{
    /* ----- 检查是否收到 APP 的录入指令 ----- */
    if (g_cmd.enroll_fp && !g_fp_enrolling)
    {
        fp_enroll_start(g_cmd.fp_enroll_id);
        g_cmd.enroll_fp = 0;   /* 清除命令，防止重复触发 */
        g_cmd_dirty = true;    /* 立即上报录入开始状态 */
        return;
    }

    /* ----- 正在录入中：执行一步 ----- */
    if (g_fp_enrolling)
    {
        fp_err_t r = fp_enroll_tick();

        if (r == FP_OK)
        {
            /* 录入完成（step==5），上报成功 */
            g_cmd_dirty = true;
        }
        else if (r != (fp_err_t)PS_NO_FINGER)
        {
            /* 录入失败（图像质量差/通信错误），上报失败状态 */
            g_cmd_dirty = true;
        }
        /* PS_NO_FINGER 表示等待下次按指，无需上报 */
        return;   /* 录入期间不做识别 */
    }

    /* ----- 正常识别：无手指时快速返回 ----- */
    uint16_t id = 0, score = 0;
    fp_err_t fp_result = fp_identify(&id, &score);

    if (fp_result == FP_OK)
    {
        g_cmd.door_open = 1;
        s_door_close_cnt = DOOR_AUTO_CLOSE_TICKS;   /* 启动 5s 自动关门倒计时 */
        g_cmd_dirty = true;   /* 立即上报门已开 */
    }
    else if (fp_result == FP_ERR_NOT_FOUND)
    {
        /* 指纹识别失败（库中无此指纹）：触发 300ms 蜂鸣报警 */
        s_buzzer_off_cnt = BUZZER_FAIL_TICKS;
        buzzer_on();
    }
    /* FP_ERR_NO_FINGER：无手指，正常等待，不处理 */
}
