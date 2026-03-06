/**
 * @file uart_esp.h
 * @brief RA6M5 与 ESP8266 之间的串口通信
 *
 * 架构说明：
 *   APP → 华为云MQTT → ESP8266 → 串口 → RA6M5 → 控制硬件
 *   传感器 → RA6M5 → 串口 → ESP8266 → 华为云MQTT → APP
 *
 * 通信协议（串口，115200波特率，\n结尾的JSON行）：
 *   下行（ESP8266发给RA6M5）：
 *     {"cmd":"SetLED","switch":"on","brightness":80}\n
 *   上行（RA6M5发给ESP8266）：
 *     {"temp":25.5,"humi":60.0,"waterTemp":50.0}\n
 *
 * 使用步骤：
 *   1. 在 FSP Smart Configurator 中添加 r_sci_uart（见下方说明）
 *   2. 调用 uart_esp_init() 初始化
 *   3. 主循环中调用 uart_esp_process() 处理命令
 *   4. 需要上报数据时调用 uart_esp_report_sensors()
 *
 * FSP 配置（在 configuration.xml 中添加）：
 *   - Stacks → New Stack → r_sci_uart
 *   - Name: uart_esp
 *   - Baud Rate: 115200
 *   - Callback: uart_esp_callback
 *   - 选择一个可用 SCI 通道，分配 TX/RX 引脚
 */
#ifndef UART_ESP_H_
#define UART_ESP_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 设备状态（主程序读写） ===== */
typedef struct {
    uint8_t  led_on;
    uint8_t  led_brightness;   /* 0-100 */
    char     led_mode[16];     /* "daily","movie","party","night","festival" */
    uint8_t  fan_speed;        /* 0=关, 1/2/3=档 */
    uint8_t  heater_on;
    float    heater_target_temp;
    uint8_t  window_open;      /* 窗户舵机：1=开 0=关 */
    uint8_t  curtain_open;     /* 窗帘电机：1=开 0=关 */
    uint8_t  ac_on;            /* TEC1-12705 半导体制冷空调 */
    uint8_t  ac_speed;
    uint8_t  humidifier_on;    /* 加湿器（独立于空调）*/
    uint8_t  door_open;
    /* ---- 指纹录入 ---- */
    uint8_t  enroll_fp;        /* 1=开始录入，执行后自动清0 */
    uint8_t  fp_enroll_id;     /* 录入到哪个库 ID（0~199）*/
} DeviceCmd_t;

extern DeviceCmd_t g_cmd;      /* 当前收到的最新控制命令 */
extern volatile bool g_cmd_dirty; /* 收到新命令时置 true，上报后清除 */

/* ===== 函数声明 ===== */
void uart_esp_init(void);
int  my_printf(const char *format, ...);   /* 格式化输出到 ESP8266 串口 */
void uart_esp_process(void);                              /* 主循环调用，处理收到的命令 */
void uart_esp_report_sensors(float temp, float humi,     /* 上报传感器数据（仅3项） */
                             float water_temp);
void uart_esp_report_all(float temp, float humi,         /* 上报全部云端属性 */
                         float water_temp, float heater_temp,
                         uint8_t rain_detected);          /* 雨滴传感器状态 */

/* FSP UART 中断回调（在FSP中填写此名称） */
void uart_esp_callback(uart_callback_args_t *p_args);

#ifdef __cplusplus
}
#endif

#endif /* UART_ESP_H_ */
