# Transposición local

El reproductor y la exportación comparten el mismo procesamiento de PCM. La transposición conserva la envolvente de formantes y compensa la latencia de entrada y salida al delimitar un fragmento. El cambio de velocidad sin transposición conserva su ruta existente.

Fuentes MIT incluidas con el APK:

- [Signalsmith Stretch](https://github.com/Signalsmith-Audio/signalsmith-stretch/tree/88061fd4eda56a2353c5d65c74aa3f4ccf76f9da)
- [Signalsmith Linear](https://github.com/Signalsmith-Audio/linear/tree/7bb1c8f36794d6980080ce817c91f8da8fe56a66)

Para regenerar la biblioteca incluida, ejecute desde la raíz con clang++ del Android NDK r27d en PATH:

```sh
clang++ --target=aarch64-linux-android30 -O3 -std=c++17 -fPIC -fvisibility=hidden -shared -static-libstdc++ -Wl,-z,max-page-size=16384 -Wl,-s -Inative/pitch native/pitch/pitch.cpp -o native/pitch/libbmspitch.so
```
