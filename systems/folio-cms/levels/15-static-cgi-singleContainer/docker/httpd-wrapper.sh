#!/bin/sh
# 只给 httpd 使用 buster 运行库，PHP-FPM 仍使用镜像自带库。
LD_LIBRARY_PATH=/opt/httpd-compat exec /usr/local/apache2/bin/httpd "$@"
