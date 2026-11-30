#!/usr/bin/env bash
# 一键打包交付物：编译 + 测试 + 胖 jar + 配置模板 + 文档 -> deliverable/
set -euo pipefail
cd "$(dirname "$0")/.."

mvn -q clean package
rm -rf deliverable
mkdir -p deliverable/config deliverable/docs
cp target/peer-review.jar deliverable/peer-review.jar
cp src/main/resources/config.default.properties deliverable/config/app.properties
cp README.md deliverable/README.md
cp docs/*.md docs/uml.puml deliverable/docs/
mkdir -p deliverable/sql
cp src/main/resources/db/*.sql deliverable/sql/
echo "交付物已生成：$(pwd)/deliverable"
