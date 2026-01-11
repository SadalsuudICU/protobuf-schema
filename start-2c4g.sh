#!/bin/bash

# ========================================
# 启动脚本 - 2C4G 环境
# ========================================

APP_NAME="protobuf-schema"
JAR_FILE="target/${APP_NAME}-1.0-SNAPSHOT.jar"
JVM_OPTIONS_FILE="jvm-2c4g.options"
LOG_DIR="logs"

# 创建日志目录
mkdir -p ${LOG_DIR}

# 读取 JVM 参数
JVM_OPTS=$(cat ${JVM_OPTIONS_FILE} | grep -v '^#' | grep -v '^$' | tr '\n' ' ')

echo "========================================="
echo "Starting ${APP_NAME}..."
echo "JVM Options: ${JVM_OPTS}"
echo "========================================="

# 启动应用
java ${JVM_OPTS} -jar ${JAR_FILE}
