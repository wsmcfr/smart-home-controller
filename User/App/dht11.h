/**
 * @file dht11.h
 * @brief DHT11 / DHT22 单总线温湿度传感器驱动
 *
 * ┌─────────────────────────────────────────────────────┐
 * │  接线                                                │
 * │  DHT11/22 模块    RA6M5                             │
 * │  VCC   ──→  3.3V                                   │
 * │  GND   ──→  GND                                    │
 * │  DATA  ──→  P07_00                                 │
 * │  （模块板上已有 10kΩ 上拉电阻，无需外接）           │
 * ├─────────────────────────────────────────────────────┤
 * │  FSP 配置                                           │
 * │  P07_00：Output Mode，Initial Output = High         │
 * │  （驱动内部会自行切换输入/输出方向）                 │
 * └─────────────────────────────────────────────────────┘
 */
#ifndef DHT11_H_
#define DHT11_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 引脚定义（根据实际接线修改）===== */
#define DHT11_PIN   BSP_IO_PORT_07_PIN_00

typedef enum {
    DHT11_OK            = 0,
    DHT11_ERR_TIMEOUT   = 1,   /* 总线无响应 */
    DHT11_ERR_CHECKSUM  = 2,   /* 校验和错误 */
} dht11_err_t;

/**
 * @brief 读取 DHT11/DHT22 温湿度（阻塞约 25ms）
 * @param temp  输出：温度（°C）
 * @param humi  输出：湿度（%RH）
 * @return DHT11_OK 成功，其余失败保留上次值
 */
dht11_err_t dht11_read(float *temp, float *humi);

#ifdef __cplusplus
}
#endif

#endif /* DHT11_H_ */
