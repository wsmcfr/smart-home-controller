/**
 * @file ds18b20.h
 * @brief DS18B20 防水温度传感器驱动（1-Wire 单总线）
 *
 * ┌─────────────────────────────────────────────────────┐
 * │  接线                                                │
 * │  DS18B20 防水探头    RA6M5                          │
 * │  红线 VCC  ──→  3.3V                               │
 * │  黑线 GND  ──→  GND                                │
 * │  黄线 DATA ──→  P07_01                             │
 * │  （DATA 与 VCC 之间需 4.7kΩ 上拉电阻）              │
 * └─────────────────────────────────────────────────────┘
 *
 * FSP 配置：
 *   P07_01：Output Mode，Initial Output = High
 */
#ifndef DS18B20_H_
#define DS18B20_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 引脚定义（根据实际接线修改）===== */
#define DS18B20_PIN   BSP_IO_PORT_07_PIN_01

typedef enum {
    DS18B20_OK           = 0,
    DS18B20_ERR_NORESP   = 1,   /* 总线无响应（无设备） */
    DS18B20_ERR_TIMEOUT  = 2,   /* 读取超时 */
} ds18b20_err_t;

/**
 * @brief 读取 DS18B20 温度（阻塞约 750ms，12bit 分辨率）
 * @param temp  输出：温度（°C，精度 0.0625°C）
 * @return DS18B20_OK 成功，其余失败保留上次值
 */
ds18b20_err_t ds18b20_read(float *temp);

#ifdef __cplusplus
}
#endif

#endif /* DS18B20_H_ */
