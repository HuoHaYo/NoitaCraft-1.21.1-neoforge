#!/bin/bash

# NoitaCraft 开发脚本
# 1. 清除Gradle进程
# 2. 版本号 c += 1
# 3. Build
# 4. Run Client

cd "$(dirname "$0")"

echo "=== Step 1: Killing Gradle processes ==="
./gradlew --stop 2>/dev/null || true
# Windows: also kill any java processes running gradle
taskkill /F /IM java.exe 2>/dev/null || true
sleep 2

echo ""
echo "=== Step 2: Incrementing version ==="
PROPS_FILE="gradle.properties"

# 读取当前版本
CURRENT_VERSION=$(grep "^mod_version=" "$PROPS_FILE" | cut -d'=' -f2)
echo "Current version: $CURRENT_VERSION"

# 解析版本号 a.b.c
IFS='.' read -r MAJOR MINOR PATCH <<< "$CURRENT_VERSION"

# c += 1
NEW_PATCH=$((PATCH + 1))
NEW_VERSION="$MAJOR.$MINOR.$NEW_PATCH"

# 更新 gradle.properties
if [[ "$OSTYPE" == "msys" || "$OSTYPE" == "win32" ]]; then
    # Windows
    sed -i "s/^mod_version=.*/mod_version=$NEW_VERSION/" "$PROPS_FILE"
else
    # Unix
    sed -i '' "s/^mod_version=.*/mod_version=$NEW_VERSION/" "$PROPS_FILE"
fi

echo "New version: $NEW_VERSION"

echo ""
echo "=== Step 3: Building ==="
./gradlew build --warning-mode=none

if [ $? -ne 0 ]; then
    echo "Build failed!"
    exit 1
fi

echo ""
echo "=== Step 4: Running Client ==="
./gradlew runClient