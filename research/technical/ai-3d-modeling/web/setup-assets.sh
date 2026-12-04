#!/usr/bin/env bash
# 把 three.js 里预览需要的几个文件拷到 ./v/，仓库不托管第三方库
set -e
VER="${THREE_VER:-0.169.0}"
npm install "three@$VER" --no-audit --no-fund
mkdir -p v/three v/jsm/{loaders,libs,shaders,controls}
cp "node_modules/three/build/three.module.js" v/three/
cp node_modules/three/examples/jsm/loaders/MMDLoader.js node_modules/three/examples/jsm/loaders/TGALoader.js v/jsm/loaders/
cp node_modules/three/examples/jsm/libs/mmdparser.module.js v/jsm/libs/
cp node_modules/three/examples/jsm/shaders/MMDToonShader.js v/jsm/shaders/
cp node_modules/three/examples/jsm/controls/OrbitControls.js v/jsm/controls/
echo "资源就绪：three@$VER"
