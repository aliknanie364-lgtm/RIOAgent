#!/bin/bash
cd "$(dirname "$0")/.."
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME=/root/Android
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH
exec ./gradlew "$@"