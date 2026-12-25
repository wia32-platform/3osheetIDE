# 3osheet

A desktop IDE for programming controllers that run the WIA32 virtual machine.

- Ladder diagram (LD) editor with function blocks, variables and scripts
- WIA32 assembler (ASM) sheets and HMI (SCH) sheets
- Linear, Scan, RTOS and Hybrid operating systems
- XML target device descriptions (STM32G030F6P6 included)
- Serial programmer: write, erase, write memory, poll variables online

## Build

Requires JDK 17 or newer (up to 24). The first build downloads Gradle and the dependencies.

```sh
./gradlew          # Linux, macOS
gradlew.bat        # Windows (PowerShell: .\gradlew.bat)
```

The result is a self-contained `dist/3osheet.jar`:

```sh
java -jar dist/3osheet.jar
```

To run from sources: `./gradlew :app:run`.

## Compiler

Producing a firmware image (`.wia`) requires the WIA32 compiler, which is **not part of this repository**.
Select it in the IDE build options.

## Source layout

Java sources are in `app/src/main/java/org/wia32ide`, resources (function blocks, OS and target
descriptions) are in `app/src/main/resources`.

- `LD_Unit` is the textual representation of a function block.
- `FBD` is the graphical representation of a block used for drawing.

## License

Copyright (C) 2026 the 3osheet authors.

Licensed under the [GNU Affero General Public License v3.0](LICENSE) (AGPL-3.0-only),
without any warranty.

Third-party dependencies: [Jackson](https://github.com/FasterXML/jackson) (Apache-2.0),
[jSerialComm](https://github.com/Fazecast/jSerialComm) (Apache-2.0 or LGPL-3.0).
