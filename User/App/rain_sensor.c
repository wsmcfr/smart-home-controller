/**
 * @file rain_sensor.c
 * @brief 雨滴传感器实现
 */
#include "rain_sensor.h"

extern ioport_instance_ctrl_t g_ioport_ctrl;

/* DO 低电平有效（有雨 = LOW） */
uint8_t rain_sensor_read(void)
{
    bsp_io_level_t level = BSP_IO_LEVEL_HIGH;
    R_IOPORT_PinRead(&g_ioport_ctrl, RAIN_SENSOR_PIN, &level);
    return (level == BSP_IO_LEVEL_LOW) ? 1U : 0U;
}
