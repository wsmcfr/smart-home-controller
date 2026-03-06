/**
 * @file rain_sensor.h
 * @brief 雨滴传感器数字输入
 *
 * ┌─────────────────────────────────────────────────────────┐
 * │  引脚接线（以 YL-83 / FC-37 常见模块为例）               │
 * │  传感器模块          RA6M5                               │
 * │  VCC   ──→  3.3V                                        │
 * │  GND   ──→  GND                                         │
 * │  DO    ──→  P05_02（数字输出）                           │
 * │  AO       （模拟输出，暂不使用）                         │
 * ├─────────────────────────────────────────────────────────┤
 * │  DO 电平逻辑（典型值，可通过模块上电位器调节灵敏度）      │
 * │  无雨水：DO = HIGH                                       │
 * │  检测到雨：DO = LOW（触发自动关窗）                      │
 * └─────────────────────────────────────────────────────────┘
 *
 * FSP 配置：
 *   将 P05_02 在 Smart Configurator → Pins 中配置为
 *   Input Mode（建议启用内部上拉 Pull-Up，避免悬空误触发）
 */
#ifndef RAIN_SENSOR_H_
#define RAIN_SENSOR_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 雨滴传感器 DO 引脚（根据实际接线修改）===== */
#define RAIN_SENSOR_PIN   BSP_IO_PORT_05_PIN_02

/**
 * @brief 读取雨滴传感器状态
 * @return 1 = 检测到雨水（DO = LOW）
 *         0 = 无雨（DO = HIGH）
 */
uint8_t rain_sensor_read(void);

#ifdef __cplusplus
}
#endif

#endif /* RAIN_SENSOR_H_ */
