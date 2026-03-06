/**
 * @file uart_esp.c
 * @brief RA6M5 与 ESP8266 之间的串口通信实现
 */
#include "uart_esp.h"
#include "ws2812b.h"
#include <stdarg.h>

/* FSP 生成的 UART 实例（名称要与 FSP 中配置的一致） */
extern uart_instance_t const g_uart_esp;

/* ===== 接收环形缓冲区 ===== */
#define RX_BUF 512
static volatile uint8_t  rx_buf[RX_BUF];
static volatile uint32_t rx_head = 0, rx_tail = 0;
static volatile bool     tx_done = false;

/* ===== 全局命令状态 ===== */
volatile bool g_cmd_dirty = false;   /* 收到新命令后立即上报标志 */
DeviceCmd_t g_cmd = {
    .led_on = 0, .led_brightness = 60, .led_mode = "daily",
    .fan_speed = 0, .heater_on = 0, .heater_target_temp = 55.0f,
    .window_open = 0, .curtain_open = 0,
    .ac_on = 0, .ac_speed = 1,
    .humidifier_on = 0, .door_open = 0
};

/* ===== FSP UART 中断回调 ===== */
void uart_esp_callback(uart_callback_args_t *p_args)
{
    if (p_args->event == UART_EVENT_RX_CHAR) {
        uint32_t next = (rx_head + 1) % RX_BUF;
        if (next != rx_tail) {
            rx_buf[rx_head] = (uint8_t)p_args->data;
            rx_head = next;
        }
    } else if (p_args->event == UART_EVENT_TX_COMPLETE) {
        tx_done = true;
    }
}

/* ===== 初始化 ===== */
void uart_esp_init(void)
{
    g_uart_esp.p_api->open(g_uart_esp.p_ctrl, g_uart_esp.p_cfg);
}

/* ===== 发送字符串给 ESP8266 ===== */
static void uart_send(const char *str)
{
    uint32_t len = (uint32_t)strlen(str);
    tx_done = false;
    g_uart_esp.p_api->write(g_uart_esp.p_ctrl, (const uint8_t *)str, len);
    for (uint32_t i = 0; i < 300000 && !tx_done; i++) { __NOP(); }
}

/* ===== 从 JSON 提取字符串值（"key":"value"） ===== */
static bool get_str(const char *json, const char *key, char *out, int out_sz)
{
    char search[32];
    snprintf(search, sizeof(search), "\"%s\":\"", key);
    const char *p = strstr(json, search);
    if (!p) return false;
    p += strlen(search);
    int i = 0;
    while (*p && *p != '"' && i < out_sz - 1) out[i++] = *p++;
    out[i] = '\0';
    return true;
}

/* ===== 从 JSON 提取整数值（"key":123） ===== */
static bool get_int(const char *json, const char *key, int *out)
{
    char search[32];
    snprintf(search, sizeof(search), "\"%s\":", key);
    const char *p = strstr(json, search);
    if (!p) return false;
    p += strlen(search);
    while (*p == ' ') p++;
    *out = atoi(p);
    return true;
}

/* ===== 从 JSON 提取浮点值（"key":55.5）===== */
static bool get_float(const char *json, const char *key, float *out)
{
    char search[32];
    snprintf(search, sizeof(search), "\"%s\":", key);
    const char *p = strstr(json, search);
    if (!p) return false;
    p += strlen(search);
    while (*p == ' ') p++;
    *out = (float)atof(p);
    return true;
}

/* ===== 解析一行 JSON 命令 ===== */
static void parse_line(const char *line)
{
    char cmd[32] = {0}, val[32] = {0};
    int  ival = 0;

    if (!get_str(line, "cmd", cmd, sizeof(cmd))) return;

    if (strcmp(cmd, "SetLED") == 0) {
        if (get_str(line, "switch", val, sizeof(val)))
            g_cmd.led_on = strcmp(val, "on") == 0;
        if (get_int(line, "brightness", &ival))
            g_cmd.led_brightness = (uint8_t)ival;
    }
    else if (strcmp(cmd, "SetLEDMode") == 0) {
        get_str(line, "mode", g_cmd.led_mode, sizeof(g_cmd.led_mode));
        g_cmd.led_on = 1;
    }
    else if (strcmp(cmd, "SetBrightness") == 0) {
        if (get_int(line, "value", &ival))
            g_cmd.led_brightness = (uint8_t)ival;
    }
    else if (strcmp(cmd, "SetFan") == 0) {
        if (get_int(line, "speed", &ival))
            g_cmd.fan_speed = (uint8_t)ival;
    }
    else if (strcmp(cmd, "SetHeater") == 0) {
        if (get_str(line, "switch", val, sizeof(val)))
            g_cmd.heater_on = strcmp(val, "on") == 0;
        /* 修复4：用 get_float 解析，保留小数（如 55.5°C）*/
        float fval = 0.0f;
        if (get_float(line, "target_temp", &fval))
            g_cmd.heater_target_temp = fval;
    }
    else if (strcmp(cmd, "SetColor") == 0) {
        /* 修复1：解析 SetColor 命令，r/g/b 各 0-255 */
        int r = 0, g = 0, b = 0;
        get_int(line, "r", &r);
        get_int(line, "g", &g);
        get_int(line, "b", &b);
        ws2812_set_custom_color((uint8_t)r, (uint8_t)g, (uint8_t)b);
        strcpy(g_cmd.led_mode, "custom");
        g_cmd.led_on = 1;
    }
    else if (strcmp(cmd, "SetWindow") == 0) {
        if (get_str(line, "state", val, sizeof(val)))
            g_cmd.window_open = strcmp(val, "open") == 0;
    }
    else if (strcmp(cmd, "SetAC") == 0) {
        if (get_str(line, "switch", val, sizeof(val)))
            g_cmd.ac_on = strcmp(val, "on") == 0;
        if (get_int(line, "speed", &ival))
            g_cmd.ac_speed = (uint8_t)ival;
    }
    else if (strcmp(cmd, "SetHumidifier") == 0) {
        if (get_str(line, "switch", val, sizeof(val)))
            g_cmd.humidifier_on = strcmp(val, "on") == 0;
    }
    else if (strcmp(cmd, "SetCurtain") == 0) {
        if (get_str(line, "state", val, sizeof(val)))
            g_cmd.curtain_open = strcmp(val, "open") == 0;
    }
    else if (strcmp(cmd, "SetDoor") == 0) {
        if (get_str(line, "state", val, sizeof(val)))
            g_cmd.door_open = strcmp(val, "open") == 0;
    }
    else if (strcmp(cmd, "EnrollFP") == 0) {
        /* APP发来录入指纹命令：{"cmd":"EnrollFP","id":0}
         * id 为指纹库存储位置（0~199），不填默认为 0 */
        g_cmd.fp_enroll_id = 0;
        if (get_int(line, "id", &ival))
            g_cmd.fp_enroll_id = (uint8_t)ival;
        g_cmd.enroll_fp = 1;
    }
    else if (strcmp(cmd, "SetScene") == 0) {
        char scene[16] = {0};
        get_str(line, "name", scene, sizeof(scene));
        if (strcmp(scene, "home") == 0) {
            g_cmd.led_on = 1; g_cmd.ac_on = 1; g_cmd.door_open = 1;
            g_cmd.curtain_open = 1;
            /* 修复6：回家时重置为日常灯光模式 */
            strcpy(g_cmd.led_mode, "daily");
        } else if (strcmp(scene, "away") == 0) {
            g_cmd.led_on = 0; g_cmd.ac_on = 0; g_cmd.door_open = 0;
            g_cmd.curtain_open = 0; g_cmd.window_open = 0;
        } else if (strcmp(scene, "sleep") == 0) {
            /* 修复8：睡眠模式需要先确保灯已开启，才能显示夜间微光 */
            g_cmd.led_on = 1;
            g_cmd.led_brightness = 10;
            strcpy(g_cmd.led_mode, "night");
            g_cmd.door_open = 0;   /* 睡眠模式关门（与 App 描述一致）*/
        } else if (strcmp(scene, "movie") == 0) {
            strcpy(g_cmd.led_mode, "movie"); g_cmd.led_on = 1;
        } else if (strcmp(scene, "party") == 0) {
            strcpy(g_cmd.led_mode, "party"); g_cmd.led_on = 1;
        }
    }
}

/* ===== 主循环调用：从缓冲区读取并处理完整的行 ===== */
static char line_buf[256];
static uint32_t line_pos = 0;

void uart_esp_process(void)
{
    while (rx_head != rx_tail) {
        uint8_t c = rx_buf[rx_tail];
        rx_tail = (rx_tail + 1) % RX_BUF;

        if (c == '\n') {
            line_buf[line_pos] = '\0';
            if (line_pos > 2) {
                parse_line(line_buf);   /* 解析完整一行 */
                g_cmd_dirty = true;     /* 通知调度器立即上报新状态 */
            }
            line_pos = 0;
        } else if (c != '\r' && line_pos < sizeof(line_buf) - 1) {
            line_buf[line_pos++] = (char)c;
        }
    }
}

/* ===== 上报传感器数据给 ESP8266（由ESP8266转发到云端） ===== */
void uart_esp_report_sensors(float temp, float humi, float water_temp)
{
    char buf[128];
    snprintf(buf, sizeof(buf),
             "{\"temperature\":%.1f,\"humidity\":%.1f,\"water_temp\":%.1f}\n",
             (double)temp, (double)humi, (double)water_temp);
    uart_send(buf);
}

/* ===== 上报全部云端属性（属性名与华为云模型完全对应）===== */
/* 新增：curtain_state, window_state, rain_detected, fp_enrolling, fp_enroll_step */
void uart_esp_report_all(float temp, float humi, float water_temp, float heater_temp,
                         uint8_t rain_detected)
{
    /* 引用外部全局变量 */
    extern volatile bool    g_fp_enrolling;
    extern volatile uint8_t g_fp_enroll_step;
    /* 修复5：上报窗帘实际硬件状态，而非命令字段 */
    extern volatile uint8_t g_curtain_is_open;

    char buf[512];
    snprintf(buf, sizeof(buf),
             "{\"temperature\":%.1f,\"humidity\":%.1f,\"water_temp\":%.1f,"
             "\"heater_temp\":%.1f,\"led_brightness\":%d,"
             "\"door_state\":\"%s\",\"window_state\":\"%s\",\"curtain_state\":\"%s\","
             "\"led_mode\":\"%s\",\"led_on\":%s,\"heater_on\":%s,"
             "\"ac_on\":%s,\"humidifier_on\":%s,\"fan_speed\":%d,\"rain_detected\":%s,"
             "\"fp_enrolling\":%s,\"fp_enroll_step\":%d}\n",
             (double)temp, (double)humi, (double)water_temp, (double)heater_temp,
             g_cmd.led_brightness,
             g_cmd.door_open       ? "open"  : "close",
             g_cmd.window_open     ? "open"  : "close",
             g_curtain_is_open     ? "open"  : "close",   /* 修复5：实际硬件状态 */
             g_cmd.led_mode,
             g_cmd.led_on        ? "true"  : "false",
             g_cmd.heater_on     ? "true"  : "false",
             g_cmd.ac_on         ? "true"  : "false",
             g_cmd.humidifier_on ? "true"  : "false",
             g_cmd.fan_speed,
             rain_detected       ? "true"  : "false",
             g_fp_enrolling      ? "true"  : "false",
             g_fp_enroll_step);
    uart_send(buf);
}

/* ===== my_printf：格式化输出到 ESP8266 串口（与 STM32 用法类似） ===== */
int my_printf(const char *format, ...)
{
    char buffer[256];
    va_list args;
    va_start(args, format);
    int len = vsnprintf(buffer, sizeof(buffer), format, args);
    va_end(args);
    if (len > 0)
        uart_send(buffer);
    return len;
}
