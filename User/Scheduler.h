#ifndef __SCHEDULER_H__
#define __SCHEDULER_H__

#include "System.h"

/* 任务控制块（与原版结构相同） */
typedef struct
{
    void (*task)(void);       /* 任务函数指针 */
    uint32_t current_time;    /* 执行周期（ms） */
    uint32_t last_time;       /* 上次执行时间戳 */
} task_t;

void System_Init(void);
void Scheduler_Run(void);

#endif /* __SCHEDULER_H__ */
