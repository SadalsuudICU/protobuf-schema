@echo off
REM ========================================
REM 启动脚本 - 2C4G 环境 (Windows)
REM ========================================

set APP_NAME=protobuf-schema
set JAR_FILE=target\%APP_NAME%-1.0-SNAPSHOT.jar
set JVM_OPTIONS_FILE=jvm-2c4g.options
set LOG_DIR=logs

REM 创建日志目录
if not exist %LOG_DIR% mkdir %LOG_DIR%

echo =========================================
echo Starting %APP_NAME%...
echo =========================================

REM 启动应用 (Windows 不支持从文件读取参数，需要手动配置)
java ^
  -Xms3072m ^
  -Xmx3072m ^
  -XX:+UseG1GC ^
  -XX:MaxGCPauseMillis=200 ^
  -XX:G1HeapRegionSize=8m ^
  -XX:MetaspaceSize=256m ^
  -XX:MaxMetaspaceSize=512m ^
  -XX:MaxDirectMemorySize=512m ^
  -XX:+UseStringDeduplication ^
  -XX:+UseCompressedOops ^
  -Xss512k ^
  -XX:+HeapDumpOnOutOfMemoryError ^
  -XX:HeapDumpPath=logs\heapdump.hprof ^
  -Xlog:gc*:file=logs\gc.log:time,uptime,level,tags:filecount=5,filesize=10M ^
  -Dspring.profiles.active=prod ^
  -Dserver.port=8080 ^
  -jar %JAR_FILE%
