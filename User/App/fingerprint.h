/**
 * @file fingerprint.h
 * @brief 海凌科 ZW101 指纹模块驱动
 *
 * ┌─────────────────────────────────────────────────────┐
 * │  接线（TTL UART，3.3V 供电）                         │
 * │  ZW101        RA6M5                                 │
 * │  VCC  ──→ 3.3V                                     │
 * │  GND  ──→ GND                                      │
 * │  TX   ──→ SCI3_RX（P04_08）                        │
 * │  RX   ──→ SCI3_TX（P04_09）                        │
 * └─────────────────────────────────────────────────────┘
 *
 * FSP 配置：
 *   r_sci_uart，名称 uart_fp，波特率 57600
 *   Callback: fp_uart_callback，TX: P04_09, RX: P04_08
 */
#ifndef FINGERPRINT_H_
#define FINGERPRINT_H_

#include "../System.h"

#ifdef __cplusplus
extern "C" {
#endif

/* ===== 来自 demo fp_syno_protocol.h 的错误码 ===== */
#define PS_OK               0x00
#define PS_NO_FINGER        0x02   /* 无手指（正常，非错误）*/
#define PS_NOT_SEARCHED     0x09   /* 搜索不到指纹 */
#define PS_HANGOVER_UNREMOVE 0x17  /* 手指未离开（上次按压未松开）*/

typedef enum {
    FP_OK            = PS_OK,
    FP_ERR_NO_FINGER = PS_NO_FINGER,
    FP_ERR_NOT_FOUND = PS_NOT_SEARCHED,
    FP_ERR_TIMEOUT   = 0xFE,   /* 通信超时（自定义）*/
    FP_ERR_COMM      = 0xFF,   /* 通信错误（自定义）*/
} fp_err_t;

/* ===== 录入相关 ===== */
#define FP_ENROLL_STEPS   5    /* 每次录入需按指 5 次（来自 demo FP_SYNO_ENROLL_COUNTER）*/

/**
 * 录入状态（供 Scheduler / 上报使用）
 * g_fp_enrolling：true 表示正在录入中
 * g_fp_enroll_step：已完成的按指次数（0~5，5 表示录入完成）
 */
extern volatile bool    g_fp_enrolling;
extern volatile uint8_t g_fp_enroll_step;

/* ===== API ===== */

/** 初始化指纹模块（打开 UART）*/
void fp_init(void);

/**
 * @brief 识别一次指纹（阻塞）
 * @return FP_OK=成功并开门, FP_ERR_NO_FINGER=无手指, FP_ERR_NOT_FOUND=库中无此指纹
 */
fp_err_t fp_identify(uint16_t *matched_id, uint16_t *score);

/**
 * @brief 开始指纹录入（由 APP 命令触发）
 * @param page_id  指纹库存储位置（0~199），同一位置录入会覆盖旧指纹
 */
void fp_enroll_start(uint8_t page_id);

/**
 * @brief 录入流程单步执行（每次调度器调用执行一步）
 * @return FP_OK               = 录入完成（所有 5 次均成功并已存储）
 *         FP_ERR_NO_FINGER    = 等待手指按下（或手指未松开），请下次再试
 *         其他                = 录入失败（通信错误/图像质量差等）
 */
fp_err_t fp_enroll_tick(void);

/** FSP UART 中断回调（在 FSP 中填写此名称）*/
void fp_uart_callback(uart_callback_args_t *p_args);

#ifdef __cplusplus
}
#endif

#endif /* FINGERPRINT_H_ */
