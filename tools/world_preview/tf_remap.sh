#!/bin/bash
# Makes a copy of the TerraformGenerator jar that runs in MockBukkit (what Paper's plugin remapper does on a real server):
# old enum names (MUSHROOM_COW, GRASS...) renamed, calls on Biome / PatternType (interfaces now) made interface calls.
# tf_remap.sh <TerraformGenerator.jar> <out.jar> <scratch dir with remap.py + compiled Itf>
set -e
python3 "$3/remap.py" "$1" "$3/tf-step1.jar"
java -cp "$3/out:$CP" Itf "$3/tf-step1.jar" "$2"
