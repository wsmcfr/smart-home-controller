/**
 * @file curtain.h
 * @brief 窗帘 DC 电机控制（L298N H 桥驱动）
 *
 * ┌─────────────────────────────────────────────────────────┐
 * │  引脚接线                                                │
 * │  RA6M5               L298N 模块          电机            │
 * │  P05_00 ──→ IN1    ENA 跳线帽接上       正转（开帘）      │
 * │  P05_01 ──→ IN2                         反转（关帘）      │
 * │  GND    ──→ GND                                          │
 * │  12V 外供 ──→ VS（电机电源）                              │
 * │  3.3V  ──→ VSS（逻辑电源，或5V均可）                     │
 * │  OUT1/OUT2 ──→ 电机两端                                   │
 * ├─────────────────────────────────────────────────────────┤
 * │  控制逻辑                                                │
 * │  IN1=1 IN2=0 → 正转（开帘）                              │
 * │  IN1=0 IN2=1 → 反转（关帘）                              │
 * │  IN1=0 IN2=0 → 停止                                      │
 * │  发出命令后 CURTAIN_RUN_MS 毫秒自动停止，防止堵转          │
 * └─────────────────────────────────────────────────────────┘
 *
 * FSP 配置：
 *   将 P05_00、P05_01 在 Smart Configurator → Pins 中配置为
 *   Output Mode (Initial Output: Low)
 */
#ifndef CURTAIN_H_
#define CURTAIN_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 引脚定义（根据实际接线修改）===== */
#define CURTAIN_IN1_PIN   BSP_IO_PORT_05_PIN_00   /* 正转（开帘）→ L298N IN1 */
#define CURTAIN_IN2_PIN   BSP_IO_PORT_05_PIN_01   /* 反转（关帘）→ L298N IN2 */

/* 电机持续运转时间（ms），到达端点后自动停止，防止堵转 */
#define CURTAIN_RUN_MS    4000U

/* 当前窗帘位置（供上报用）：0=关/停, 1=开 */
extern volatile uint8_t g_curtain_is_open;

void curtain_init(void);

/**
 * @brief 根据目标状态驱动电机（内部检测状态变化，避免重复启动）
 * @param open  1=开帘  0=关帘
 */
void curtain_apply(uint8_t open);

/**
 * @brief 立即停止电机
 */
void curtain_stop(void);

/**
 * @brief 在 SysTick_Handler(1ms) 中调用，倒计时自动停止
 */
void curtain_tick(void);

#ifdef __cplusplus
}
#endif

#endif /* CURTAIN_H_ */
