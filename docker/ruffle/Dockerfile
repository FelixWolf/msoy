# The tools needed to build Ruffle; see build-ruffle.sh
FROM node:24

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
