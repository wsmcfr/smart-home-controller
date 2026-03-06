/**
 * ESP8266 固件 - 华为云 IoTDA MQTT 网关
 * 使用原始 TCP 实现 MQTT（绕过 PubSubClient bug）
 */

#include <ESP8266WiFi.h>
#include <bearssl/bearssl_hmac.h>
#include <time.h>
#include <string.h>

/* 所有凭证配置在 config.h（已被 .gitignore 忽略）中，参见 config.h.example */
#include "config.h"

#define TOPIC_CMD      "$oc/devices/" DEVICE_ID "/sys/commands/#"
#define TOPIC_REPORT   "$oc/devices/" DEVICE_ID "/sys/properties/report"

WiFiClient mqttTcp;

char g_client_id[96];
char g_password[65];
String serial_buf = "";
unsigned long lastPing = 0;
uint16_t g_msg_id = 1;

/* ===== HMAC-SHA256 ===== */
void hmac_sha256_hex(const char *key, const char *data, char *hex_out) {
    br_hmac_key_context kc;
    br_hmac_context ctx;
    uint8_t mac[32];
    br_hmac_key_init(&kc, &br_sha256_vtable, key, strlen(key));
    br_hmac_init(&ctx, &kc, 0);
    br_hmac_update(&ctx, data, strlen(data));
    br_hmac_out(&ctx, mac);
    for (int i = 0; i < 32; i++) sprintf(hex_out + i * 2, "%02x", mac[i]);
    hex_out[64] = '\0';
}

/* ===== 生成凭据 ===== */
void gen_mqtt_creds() {
    time_t now = time(nullptr);
    struct tm *t = gmtime(&now);
    char ts[11];
    strftime(ts, sizeof(ts), "%Y%m%d%H", t);
    snprintf(g_client_id, sizeof(g_client_id), "%s_0_0_%s", DEVICE_ID, ts);

    /* 华为云密码：HMAC-SHA256(key=timestamp, data=DeviceSecret) */
    hmac_sha256_hex(ts, DEVICE_SECRET, g_password);

}

/* ===== MQTT 写辅助 ===== */
void mqtt_write_string(WiFiClient &c, const char *s) {
    uint16_t len = strlen(s);
    c.write((uint8_t)(len >> 8));
    c.write((uint8_t)(len & 0xFF));
    c.write((const uint8_t *)s, len);
}

void mqtt_write_remaining_len(WiFiClient &c, uint16_t rl) {
    do {
        uint8_t b = rl & 0x7F;
        rl >>= 7;
        if (rl > 0) b |= 0x80;
        c.write(b);
    } while (rl > 0);
}

/* ===== MQTT CONNECT ===== */
bool mqtt_connect() {
    if (mqttTcp.connected()) mqttTcp.stop();
    delay(100);

    if (!mqttTcp.connect(BROKER_HOST, BROKER_PORT)) {
        return false;
    }

    uint16_t cidLen  = strlen(g_client_id);
    uint16_t userLen = strlen(DEVICE_ID);
    uint16_t passLen = strlen(g_password);
    uint16_t rl = 10 + (2+cidLen) + (2+userLen) + (2+passLen);

    mqttTcp.write((uint8_t)0x10);
    mqtt_write_remaining_len(mqttTcp, rl);
    /* Variable header */
    mqttTcp.write((uint8_t)0x00); mqttTcp.write((uint8_t)0x04);
    mqttTcp.print("MQTT");
    mqttTcp.write((uint8_t)0x04);       /* MQTT 3.1.1 */
    mqttTcp.write((uint8_t)0xC2);       /* username+password+clean_session */
    mqttTcp.write((uint8_t)0x00); mqttTcp.write((uint8_t)0x3C);  /* keepalive 60s */
    /* Payload */
    mqtt_write_string(mqttTcp, g_client_id);
    mqtt_write_string(mqttTcp, DEVICE_ID);
    mqtt_write_string(mqttTcp, g_password);
    mqttTcp.flush();

    /* 等 CONNACK */
    unsigned long t0 = millis();
    while (mqttTcp.available() < 4 && millis()-t0 < 5000) delay(10);
    if (mqttTcp.available() >= 4) {
        uint8_t r[4]; mqttTcp.read(r, 4);
        if (r[3] == 0) {
            lastPing = millis();
            return true;
        }
    }
    mqttTcp.stop();
    return false;
}

/* ===== MQTT SUBSCRIBE ===== */
void mqtt_subscribe(const char *topic, uint8_t qos) {
    uint16_t topicLen = strlen(topic);
    uint16_t rl = 2 + (2 + topicLen) + 1;   /* msgId + topic + qos */
    mqttTcp.write((uint8_t)0x82);            /* SUBSCRIBE */
    mqtt_write_remaining_len(mqttTcp, rl);
    mqttTcp.write((uint8_t)(g_msg_id >> 8));
    mqttTcp.write((uint8_t)(g_msg_id & 0xFF));
    g_msg_id++;
    mqtt_write_string(mqttTcp, topic);
    mqttTcp.write(qos);
    mqttTcp.flush();
}

/* ===== MQTT PUBLISH ===== */
void mqtt_publish(const char *topic, const char *payload) {
    uint16_t topicLen = strlen(topic);
    uint16_t payloadLen = strlen(payload);
    uint16_t rl = (2 + topicLen) + payloadLen;  /* QoS 0, no msgId */
    mqttTcp.write((uint8_t)0x30);               /* PUBLISH QoS0 */
    mqtt_write_remaining_len(mqttTcp, rl);
    mqtt_write_string(mqttTcp, topic);
    mqttTcp.write((const uint8_t *)payload, payloadLen);
    mqttTcp.flush();
}

/* ===== MQTT PINGREQ ===== */
void mqtt_ping() {
    mqttTcp.write((uint8_t)0xC0);
    mqttTcp.write((uint8_t)0x00);
    mqttTcp.flush();
}

/* ===== 处理下行命令 ===== */
/* topic: 完整 MQTT topic，用于提取 request_id 并回复同步响应 */
void handle_command(const char *topic, const char *msg) {
    char cmd_name[32] = {0};
    char *p = strstr(msg, "\"command_name\":\"");
    if (!p) return;
    p += 16;
    int i = 0;
    while (*p && *p != '"' && i < 31) cmd_name[i++] = *p++;

    char paras[256] = {0};
    char *ps = strstr(msg, "\"paras\":{");
    if (ps) {
        ps += 9;
        char *pe = strchr(ps, '}');
        if (pe) {
            int plen = (int)(pe - ps);
            if (plen < (int)sizeof(paras)) memcpy(paras, ps, plen);
        }
    }

    char out[512];
    if (strlen(paras) > 0)
        snprintf(out, sizeof(out), "{\"cmd\":\"%s\",%s}\n", cmd_name, paras);
    else
        snprintf(out, sizeof(out), "{\"cmd\":\"%s\"}\n", cmd_name);

    Serial.print(out);  /* 发给 RA6M5 */

    /* ===== 发同步命令响应，防止华为云超时 =====
     * 华为云 IoTDA V5 规范：
     *   响应 topic 固定为 $oc/devices/{id}/sys/commands/response/up
     *   request_id 放在 payload 中（不放在 topic 路径里）
     * 命令 topic 格式：$oc/devices/{id}/sys/commands/request_id_{uuid}
     */
    const char *cmd_prefix = "$oc/devices/" DEVICE_ID "/sys/commands/";
    size_t prefix_len = strlen(cmd_prefix);
    if (strncmp(topic, cmd_prefix, prefix_len) == 0) {
        const char *req_id = topic + prefix_len;
        /* req_id 不为空且不含 '#'（通配符订阅时不响应）*/
        if (*req_id && strchr(req_id, '#') == NULL) {
            char resp_payload[200];
            snprintf(resp_payload, sizeof(resp_payload),
                     "{\"result_code\":0,\"request_id\":\"%s\","
                     "\"response_name\":\"%s\",\"paras\":{}}",
                     req_id, cmd_name);
            mqtt_publish("$oc/devices/" DEVICE_ID "/sys/commands/response/up",
                         resp_payload);
        }
    }
}

/* ===== MQTT loop：读包 + 心跳 ===== */
void mqtt_loop() {
    if (!mqttTcp.connected()) return;

    /* 心跳 */
    if (millis() - lastPing > 30000) {
        mqtt_ping();
        lastPing = millis();
    }

    /* 读数据 */
    while (mqttTcp.available()) {
        uint8_t hdr = mqttTcp.read();
        /* 读 remaining length */
        uint32_t rl = 0, mul = 1;
        uint8_t b;
        do {
            if (!mqttTcp.available()) { delay(10); if (!mqttTcp.available()) return; }
            b = mqttTcp.read();
            rl += (b & 0x7F) * mul;
            mul <<= 7;
        } while (b & 0x80);

        /* 读 payload */
        uint8_t buf[1024];
        uint32_t rd = 0;
        unsigned long t0 = millis();
        while (rd < rl && millis()-t0 < 3000) {
            if (mqttTcp.available()) buf[rd++] = mqttTcp.read();
            else delay(1);
            if (rd >= sizeof(buf)) break;
        }

        uint8_t type = hdr & 0xF0;
        uint8_t qos  = (hdr >> 1) & 0x03;  /* 从原始头字节提取 QoS */
        if (type == 0x30 && rd > 2) {  /* PUBLISH */
            uint16_t topicLen = (buf[0] << 8) | buf[1];
            uint16_t payloadStart = 2 + topicLen;

            /* 提取 topic 字符串（用于传给 handle_command 构造响应 topic）*/
            char topic_str[160] = {0};
            if (topicLen < sizeof(topic_str) && 2 + topicLen <= rd) {
                memcpy(topic_str, buf + 2, topicLen);
                topic_str[topicLen] = '\0';
            }

            /* QoS 1/2：topic 后紧跟 2 字节 Packet Identifier，必须跳过 */
            if (qos > 0 && payloadStart + 2 <= rd) {
                uint16_t pkt_id = ((uint16_t)buf[payloadStart] << 8) | buf[payloadStart + 1];
                payloadStart += 2;

                /* QoS 1 要求发送 PUBACK，否则华为云会反复重发 */
                if (qos == 1) {
                    mqttTcp.write((uint8_t)0x40);  /* PUBACK fixed header */
                    mqttTcp.write((uint8_t)0x02);  /* remaining length = 2 */
                    mqttTcp.write((uint8_t)(pkt_id >> 8));
                    mqttTcp.write((uint8_t)(pkt_id & 0xFF));
                    mqttTcp.flush();
                }
            }

            if (payloadStart <= rd) {
                uint16_t payloadLen = rd - payloadStart;
                char msg[512];
                if (payloadLen < sizeof(msg)) {
                    memcpy(msg, buf + payloadStart, payloadLen);
                    msg[payloadLen] = '\0';
                    handle_command(topic_str, msg);
                }
            }
        }
        /* SUBACK(0x90), PINGRESP(0xD0) 忽略 */
    }
}

/* ===== 上报传感器数据到华为云 ===== */
void report_to_cloud(const char *sensor_json) {
    /* 扩大到 640：RA6M5 全量 JSON ~450 字节 + 华为云 wrapper ~60 字节 */
    char payload[640];
    snprintf(payload, sizeof(payload),
             "{\"services\":[{\"service_id\":\"SmartHome\",\"properties\":%s}]}",
             sensor_json);
    mqtt_publish(TOPIC_REPORT, payload);
}

/* ===== 全局连接管理 ===== */
bool g_mqtt_ok = false;

void ensure_mqtt() {
    if (mqttTcp.connected() && g_mqtt_ok) return;
    g_mqtt_ok = false;
    gen_mqtt_creds();
    if (mqtt_connect()) {
        mqtt_subscribe(TOPIC_CMD, 1);
        g_mqtt_ok = true;
    } else {
        delay(5000);
    }
}

/* ===== setup ===== */
void setup() {
    Serial.begin(115200);
    delay(500);

    /* 连接 WiFi */
    WiFi.mode(WIFI_STA);
    WiFi.begin(WIFI_SSID, WIFI_PASS);
    int cnt = 0;
    while (WiFi.status() != WL_CONNECTED && cnt < 40) {
        delay(500); cnt++;
    }

    /* 同步 NTP 时间（生成 MQTT 凭据需要） */
    configTime(0, 0, "ntp.aliyun.com", "pool.ntp.org");
    time_t now = time(nullptr);
    while (now < 1000000000UL) { delay(200); now = time(nullptr); }

    ensure_mqtt();
}

/* ===== loop ===== */
void loop() {
    ensure_mqtt();
    mqtt_loop();

    /* 读取 RA6M5 串口数据 */
    while (Serial.available()) {
        char c = Serial.read();
        if (c == '\n') {
            serial_buf.trim();
            if (serial_buf.length() > 2 && serial_buf.startsWith("{")) {
                report_to_cloud(serial_buf.c_str());
            }
            serial_buf = "";
        } else {
            serial_buf += c;
        }
    }
}
