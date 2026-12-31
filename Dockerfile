# syntax=docker/dockerfile:1

# ---- Ruffle ----
# The tools needed to build our patched Ruffle (projects/ruffle)
FROM node:24 AS ruffle-tools

RUN apt-get update && apt-get install -y --no-install-recommends \
    default-jre-headless clang libclang-dev rsync && rm -rf /var/lib/apt/lists/*

RUN wget -q https://github.com/WebAssembly/binaryen/releases/download/version_129/binaryen-version_129-x86_64-linux.tar.gz -O /tmp/binaryen.tar.gz \
    && echo "50b9fa62b9abea752da92ec57e0c555fee578760cd237c40107957715d2976ba  /tmp/binaryen.tar.gz" | sha256sum -c - \
    && tar xzf /tmp/binaryen.tar.gz -C /usr/local/bin --wildcards "*/wasm-opt" --strip-components=2 \
    && rm /tmp/binaryen.tar.gz

RUN wget -q https://sh.rustup.rs -O- | sh -s -- -y --profile minimal \
    --default-toolchain 1.101.0 --target wasm32-unknown-unknown --component rust-src
ENV PATH="/root/.cargo/bin:$PATH"

# Has to match the version of wasm-bindgen in Ruffle's Cargo.lock
RUN cargo install --locked wasm-bindgen-cli --version 0.2.127

FROM ruffle-tools AS ruffle-build
# How many jobs to run at once; as many as there are CPUs if not set
ARG RUFFLE_JOBS=
ENV CARGO_FEATURES=jpegxr
# The source is synced into a cached directory, so that only what changed is compiled again. Cargo
# goes by modification times, hence those are only touched for files whose contents differ.
# There are two flavours (dual-wasm): one for current browsers, and a fallback for old ones.
RUN --mount=type=bind,source=projects/ruffle,target=/src \
    --mount=type=cache,id=msoy-ruffle-work,target=/work,sharing=locked \
    --mount=type=cache,id=msoy-ruffle-cargo,target=/root/.cargo/registry,sharing=locked \
    --mount=type=cache,id=msoy-ruffle-cargo-git,target=/root/.cargo/git,sharing=locked \
    --mount=type=cache,id=msoy-ruffle-npm,target=/root/.npm,sharing=locked \
    bash -euc ' \
        if [ ! -f /src/core/src/isolation.rs ]; then \
            echo "projects/ruffle is missing, or lacks our patch." >&2; \
            echo "Run \"git submodule update --init projects/ruffle\" first." >&2; \
            exit 1; \
        fi; \
        if [ -n "$RUFFLE_JOBS" ]; then export CARGO_BUILD_JOBS="$RUFFLE_JOBS"; fi; \
        rsync -rlp --checksum --delete --exclude .git --exclude /target --exclude node_modules \
            --exclude dist /src/ /work/; \
        cd /work/web; \
        rm -rf packages/*/dist; \
        npm ci; \
        npm run build:dual-wasm; \
        mkdir /out; \
        cp packages/selfhosted/dist/* /out/; \
        test -f /out/ruffle.js; \
        test "$(ls /out/*.wasm | wc -l)" = 2'

# Only the built files; build-ruffle.sh exports these
FROM scratch AS ruffle
COPY --from=ruffle-build /out/ /


# ---- Build stage ----
# Base build image
FROM eclipse-temurin:8-jdk-jammy AS builder

# The server itself is compiled with Java 17; GWT and Flex need Java 8
COPY --from=eclipse-temurin:17-jdk-jammy /opt/java/openjdk /opt/java17
ENV ANT_ARGS="-Djava17.home=/opt/java17"

# Install dependencies
RUN apt-get update && \
    apt-get install -y patch maven ant postgresql-client wget unzip curl git && \
    apt-get clean

# Download and install Jetty parent pom
RUN curl -L -o jetty-parent-17.pom https://repo1.maven.org/maven2/org/eclipse/jetty/jetty-parent/17/jetty-parent-17.pom && \
    mvn install:install-file \
        -Dfile=jetty-parent-17.pom \
        -DgroupId=org.eclipse.jetty \
        -DartifactId=jetty-parent \
        -Dversion=17 \
        -Dpackaging=pom && \
    rm jetty-parent-17.pom

# Set working directory
WORKDIR /msoy

# Download and extract Flex SDK
RUN wget http://fpdownload.adobe.com/pub/flex/sdk/builds/flex3/flex_sdk_3.3.0.4852.zip && \
    mkdir -p /msoy/flex3 && \
    unzip flex_sdk_3.3.0.4852.zip -d /msoy/flex3 && \
    rm flex_sdk_3.3.0.4852.zip

# Copy host repo into container; Ruffle has been built above
COPY --exclude=projects/ruffle . /msoy

# Build the project
COPY m2/settings.xml /root/.m2/settings.xml

# Build arguments for deployment type
ARG DEPLOYMENT=prod
ARG DEV_DEPLOYMENT=false

# Build msoy
RUN ant distcleanall
COPY --from=ruffle / /msoy/pages/js/ruffle/
RUN if [ "$DEPLOYMENT" = "prod" ]; then \
        ant -Druffle.prebuilt=true -Dflexsdk.dir=/msoy/flex3 -Dmaven.repo.remote=https://repo1.maven.org/maven2 \
            -Ddeployment=prod -Dmsoy.user=msoy -Dburl.user=msoy -Dmsoy.group=msoy package; \
    else \
        ant -Druffle.prebuilt=true -Dflexsdk.dir=/msoy/flex3 -Dmaven.repo.remote=https://repo1.maven.org/maven2 \
            -Ddeployment=test -Ddev_deployment=$DEV_DEPLOYMENT -Dmsoy.user=msoy -Dburl.user=msoy -Dmsoy.group=msoy package; \
    fi


# ---- Output stage ----
FROM debian:bullseye-slim
COPY --from=builder /msoy/dist/packages/*.dpkg /packages/
