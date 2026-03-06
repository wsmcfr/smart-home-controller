/**
 * @file fingerprint.c
 * @brief 海凌科 ZW101 指纹模块驱动（RA6M5 FSP）
 *
 * 识别流程：验证采图(0x01) → 生成特征(0x02) → 搜索库(0x04) → 返回 ID
 * 录入流程：注册采图(0x29) → 生成特征(0x02) → 重复5次 → 合并模板(0x05) → 存储(0x06)
 *
 * 命令字节来源：demo fp_syno_protocol.c 中的预计算常量数组
 */
#include "fingerprint.h"
#include <string.h>

extern uart_instance_t const uart_fp;

/* ============================================================
 * 固定命令字节数组（直接来自 demo 源码）
 * ============================================================ */

/* 验证采图(0x01)：checksum = 0x01+0x00+0x03+0x01 = 0x05 */
static const uint8_t CMD_MATCH_CAPTURE[] = {
    0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
    0x01, 0x00, 0x03, 0x01, 0x00, 0x05
};

/* 注册采图(0x29)：checksum = 0x01+0x00+0x03+0x29 = 0x2D */
static const uint8_t CMD_ENROLL_CAPTURE[] = {
    0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
    0x01, 0x00, 0x03, 0x29, 0x00, 0x2D
};

/* 合并模板(0x05)：checksum = 0x01+0x00+0x03+0x05 = 0x09 */
static const uint8_t CMD_GEN_TEMPLETE[] = {
    0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
    0x01, 0x00, 0x03, 0x05, 0x00, 0x09
};

/* 搜索(0x04) CharBuffer1，从 ID=0 搜 200 个：checksum = 0x01+0x00+0x08+0x04+0x01+0x00+0x00+0x00+0xC8 = 0xD7 */
static const uint8_t CMD_SEARCH[] = {
    0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
    0x01, 0x00, 0x08, 0x04,
    0x01,           /* CharBuffer1 */
    0x00, 0x00,     /* 起始页 = 0 */
    0x00, 0xC8,     /* 搜索数量 = 200 */
    0x00, 0xD7
};

/* ============================================================
 * 接收缓冲区（UART 中断填充）
 * ============================================================ */
#define RX_BUF_SZ  64
static volatile uint8_t  rx_buf[RX_BUF_SZ];
static volatile uint16_t rx_head = 0, rx_tail = 0;
static volatile bool     tx_done = false;

void fp_uart_callback(uart_callback_args_t *p_args)
{
    if (p_args->event == UART_EVENT_RX_CHAR) {
        uint16_t next = (uint16_t)((rx_head + 1U) % RX_BUF_SZ);
        if (next != rx_tail) {
            rx_buf[rx_head] = (uint8_t)p_args->data;
            rx_head = next;
        }
    } else if (p_args->event == UART_EVENT_TX_COMPLETE) {
        tx_done = true;
    }
}

/* ============================================================
 * 录入状态（全局，供 Scheduler/上报使用）
 * ============================================================ */
volatile bool    g_fp_enrolling  = false;
volatile uint8_t g_fp_enroll_step = 0;   /* 已按指次数：0~5 */

static uint8_t s_enroll_page_id = 0;   /* 当前录入到哪个库 ID */

/* ============================================================
 * 内部工具函数
 * ============================================================ */

void fp_init(void)
{
    uart_fp.p_api->open(uart_fp.p_ctrl, uart_fp.p_cfg);
}

static void fp_send(const uint8_t *cmd, uint16_t len)
{
    tx_done = false;
    uart_fp.p_api->write(uart_fp.p_ctrl, cmd, (uint32_t)len);
    for (uint32_t i = 0; i < 500000U && !tx_done; i++) { __NOP(); }
}

/* 接收完整应答包，返回 ACK_CODE（buf[9]），超时返回 FP_ERR_TIMEOUT */
static fp_err_t fp_recv_pkg(uint8_t *buf, uint16_t buf_sz, uint16_t timeout_ms)
{
    typedef enum { ST_HEAD1=0, ST_HEAD2, ST_BODY, ST_DATA } RcvSt;
    RcvSt    state   = ST_HEAD1;
    uint16_t pos     = 0;
    uint16_t pkg_len = 0;

    for (uint16_t t = 0; t < timeout_ms; t++)
    {
        while (rx_head != rx_tail)
        {
            uint8_t c = rx_buf[rx_tail];
            rx_tail = (uint16_t)((rx_tail + 1U) % RX_BUF_SZ);

            switch (state) {
                case ST_HEAD1:
                    if (c == 0xEF) {
                        pos = 0;
                        if (pos < buf_sz) buf[pos] = c;
                        pos++;
                        state = ST_HEAD2;
                    }
                    break;
                case ST_HEAD2:
                    if (c == 0x01) {
                        if (pos < buf_sz) buf[pos] = c;
                        pos++;
                        state = ST_BODY;
                    } else {
                        state = ST_HEAD1;
                    }
                    break;
                case ST_BODY:
                    if (pos < buf_sz) buf[pos] = c;
                    pos++;
                    if (pos == 9U) {
                        pkg_len = (uint16_t)((buf[7] << 8) | buf[8]);
                        state = ST_DATA;
                    }
                    break;
                case ST_DATA:
                    if (pos < buf_sz) buf[pos] = c;
                    pos++;
                    if (pos >= (uint16_t)(9U + pkg_len)) {
                        return (fp_err_t)buf[9];   /* buf[9] = ACK_CODE */
                    }
                    break;
            }
        }
        R_BSP_SoftwareDelay(1U, BSP_DELAY_UNITS_MILLISECONDS);
    }
    return FP_ERR_TIMEOUT;
}

/* 发送"生成特征"命令，buffer_id = 1~5（录入时各次用不同 buffer） */
static fp_err_t fp_send_extract(uint8_t buf_id)
{
    /* checksum = 0x01+0x00+0x04+0x02+buf_id = 0x07+buf_id */
    uint8_t cmd[13] = {
        0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
        0x01, 0x00, 0x04, 0x02,
        buf_id,
        0x00, (uint8_t)(0x07U + buf_id)
    };
    uint8_t resp[16] = {0};
    fp_send(cmd, 13U);
    return fp_recv_pkg(resp, sizeof(resp), 1000U);
}

/* 发送"存储模板"命令，buffer_id 固定=1，page_id 为指定 ID */
static fp_err_t fp_send_store(uint8_t page_id)
{
    /* checksum = 0x01+0x00+0x06+0x06+0x01+0x00+page_id = 0x0E+page_id */
    uint8_t cmd[15] = {
        0xEF, 0x01, 0xFF, 0xFF, 0xFF, 0xFF,
        0x01, 0x00, 0x06, 0x06,
        0x01,                           /* CharBuffer1 */
        0x00, page_id,                  /* page_id（高字节=0，低字节=page_id）*/
        0x00, (uint8_t)(0x0EU + page_id)
    };
    uint8_t resp[16] = {0};
    fp_send(cmd, 15U);
    return fp_recv_pkg(resp, sizeof(resp), 1000U);
}

/* ============================================================
 * 指纹识别（验证采图 → 生成特征 → 搜索库）
 * ============================================================ */
fp_err_t fp_identify(uint16_t *matched_id, uint16_t *score)
{
    uint8_t  resp[32] = {0};
    fp_err_t ret;

    fp_send(CMD_MATCH_CAPTURE, (uint16_t)sizeof(CMD_MATCH_CAPTURE));
    ret = fp_recv_pkg(resp, sizeof(resp), 500U);
    if (ret != FP_OK) return ret;

    ret = fp_send_extract(1U);
    if (ret != FP_OK) return ret;

    fp_send(CMD_SEARCH, (uint16_t)sizeof(CMD_SEARCH));
    ret = fp_recv_pkg(resp, sizeof(resp), 2300U);

    if (ret == FP_OK) {
        *matched_id = (uint16_t)((resp[10] << 8) | resp[11]);
        *score      = (uint16_t)((resp[12] << 8) | resp[13]);
        if (*score < 10U) return (fp_err_t)PS_NOT_SEARCHED;
    }
    return ret;
}

/* ============================================================
 * 指纹录入 API
 * ============================================================ */

void fp_enroll_start(uint8_t page_id)
{
    s_enroll_page_id  = page_id;
    g_fp_enroll_step  = 0;
    g_fp_enrolling    = true;
}

/**
 * 每次调度器调用执行一步：
 *   - 尝试注册采图
 *   - 无手指/手指未松开 → 返回 FP_ERR_NO_FINGER（请下次再试）
 *   - 采图成功 → 生成特征 → step++
 *   - step==5 → 合并模板 → 存储 → 结束 → 返回 FP_OK
 *   - 其他错误 → 中止录入 → 返回错误码
 */
fp_err_t fp_enroll_tick(void)
{
    uint8_t  resp[16] = {0};
    fp_err_t ret;

    /* ------- 注册采图 ------- */
    fp_send(CMD_ENROLL_CAPTURE, (uint16_t)sizeof(CMD_ENROLL_CAPTURE));
    ret = fp_recv_pkg(resp, sizeof(resp), 500U);

    if (ret == (fp_err_t)PS_NO_FINGER ||
        ret == (fp_err_t)PS_HANGOVER_UNREMOVE)
    {
        /* 等待手指按下或松开，不算错误 */
        return (fp_err_t)PS_NO_FINGER;
    }
    if (ret != FP_OK)
    {
        g_fp_enrolling   = false;
        g_fp_enroll_step = 0;
        return ret;   /* 采图失败（图像质量差等）*/
    }

    /* ------- 生成特征（存入 CharBuffer[step+1]）------- */
    ret = fp_send_extract((uint8_t)(g_fp_enroll_step + 1U));
    if (ret != FP_OK)
    {
        g_fp_enrolling   = false;
        g_fp_enroll_step = 0;
        return ret;
    }

    g_fp_enroll_step++;   /* 成功一步 */

    if (g_fp_enroll_step < FP_ENROLL_STEPS)
    {
        /* 还需要继续按指，返回 PS_NO_FINGER 告知"等待下次" */
        return (fp_err_t)PS_NO_FINGER;
    }

    /* ------- 所有 5 次均成功：合并模板 ------- */
    fp_send(CMD_GEN_TEMPLETE, (uint16_t)sizeof(CMD_GEN_TEMPLETE));
    ret = fp_recv_pkg(resp, sizeof(resp), 1000U);
    if (ret != FP_OK)
    {
        g_fp_enrolling   = false;
        g_fp_enroll_step = 0;
        return ret;
    }

    /* ------- 存储模板到指定 page_id ------- */
    ret = fp_send_store(s_enroll_page_id);
    g_fp_enrolling = false;   /* 无论成败都结束录入状态 */
    if (ret != FP_OK)
    {
        g_fp_enroll_step = 0;
        return ret;
    }

    /* 录入完成，step 保持 5 供上报显示 */
    return FP_OK;
}
