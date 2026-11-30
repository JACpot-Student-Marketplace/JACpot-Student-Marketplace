FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

RUN apt-get update && apt-get install -y wget unzip \
 && rm -rf /var/lib/apt/lists/*

# compileSdk 37 is published as platforms;android-37.0, not platforms;android-37.
ENV ANDROID_HOME=/opt/android-sdk
RUN mkdir -p "$ANDROID_HOME/platforms" "$ANDROID_HOME/build-tools" "$ANDROID_HOME/licenses" \
 && wget -q https://dl.google.com/android/repository/platform-37.0_r02.zip -O /tmp/platform.zip \
 && unzip -q /tmp/platform.zip -d "$ANDROID_HOME/platforms" \
 && ln -s android-37.0 "$ANDROID_HOME/platforms/android-37" \
 && wget -q https://dl.google.com/android/repository/build-tools_r37_linux.zip -O /tmp/build-tools.zip \
 && unzip -q /tmp/build-tools.zip -d /tmp/build-tools \
 && mv /tmp/build-tools/android-37.0 "$ANDROID_HOME/build-tools/37.0.0" \
 && rm -rf /tmp/platform.zip /tmp/build-tools.zip /tmp/build-tools \
 && printf '%s\n' \
      "24333f8a63b6825ea9c5514f83c2829b004d1fee" \
      "d56f5187479451eabf01fb78af6dfcb131a6481e" \
      "8933bad161af4178b1185d1a37fbf41ea5269c55" \
      > "$ANDROID_HOME/licenses/android-sdk-license"

COPY . .
RUN chmod +x gradlew && ./gradlew :server:installDist --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/server/build/install/server /app
CMD ["/app/bin/server"]
