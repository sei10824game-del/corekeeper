#!/bin/bash
# Full pipeline check: validate -> gen assets -> boot dev server -> run every attack of every mob once.
cd "$(dirname "$0")/.." && python3 tools/validate.py && python3 tools/gen_assets.py && \
./gradlew runServer -Pselftest --no-daemon 2>&1 | grep -E "SELFTEST|Exception|ERROR|at com.corekeeper|FAIL|error:" | head -${1:-40}
