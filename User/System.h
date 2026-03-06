#ifndef __SYSTEM_H__
#define __SYSTEM_H__

#include "hal_data.h"
#include <stdint.h>
#include <stdbool.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>

/* 全局 1ms 系统 Tick（在 SysTick_Handler 中每毫秒 +1） */
extern volatile uint32_t g_tick_ms;

#endif /* __SYSTEM_H__ */
