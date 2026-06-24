#!/bin/sh
set -e

echo "==> Iniciando aplicación Spring Boot..."
exec java $JAVA_OPTS -jar /app/app.jar \
  --spring.datasource.url=$SPRING_DATASOURCE_URL \
  --spring.datasource.username=$SPRING_DATASOURCE_USERNAME \
  --spring.datasource.password=$SPRING_DATASOURCE_PASSWORD
