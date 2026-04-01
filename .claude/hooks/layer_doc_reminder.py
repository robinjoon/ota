#!/usr/bin/env python3
"""
Claude Code 훅: 아키텍처 문서 리마인더
해당 모듈/레이어 파일을 세션 내 처음 수정할 때, 관련 문서를 먼저 읽도록 차단합니다.
같은 세션에서 두 번째 수정부터는 통과합니다.

종료 코드:
  0 = 허용
  2 = 차단 (문서를 먼저 읽으라는 메시지)
"""
import json
import os
import sys

REMINDER_DIR = "/tmp/ota_arch_reminders"

# 레이어 패턴 → 문서
LAYER_DOCS = {
    "domain": "docs/layers/domain.md",
    "service": "docs/layers/service.md",
    "controller": "docs/layers/controller.md",
    "repository": "docs/layers/repository.md",
}

# 모듈 패턴 → 문서
MODULE_DOCS = {
    "inventory": "docs/modules/inventory.md",
    "booking": "docs/modules/booking.md",
    "search": "docs/modules/search.md",
    "supplier": "docs/modules/supplier.md",
    "admin": "docs/modules/admin.md",
}


def get_marker_path(session_id, key):
    return os.path.join(REMINDER_DIR, f"{session_id}_{key}")


def should_remind(session_id, key):
    return not os.path.exists(get_marker_path(session_id, key))


def mark_reminded(session_id, key):
    os.makedirs(REMINDER_DIR, exist_ok=True)
    with open(get_marker_path(session_id, key), "w") as f:
        f.write("")


def detect_module(file_path):
    """com/ota/{module}/... 에서 module 추출"""
    for module in MODULE_DOCS:
        if f"/{module}/" in file_path:
            return module
    return None


def detect_layer(file_path):
    """com/ota/{module}/{layer}/... 에서 layer 추출"""
    for layer in LAYER_DOCS:
        if f"/{layer}/" in file_path:
            return layer
    return None


def main():
    try:
        data = json.load(sys.stdin)
    except json.JSONDecodeError:
        sys.exit(0)

    session_id = data.get("session_id", "unknown")
    file_path = data.get("tool_input", {}).get("file_path", "")
    if not file_path:
        sys.exit(0)

    # 프로젝트 소스 파일이 아니면 무시
    if "/com/ota/" not in file_path:
        sys.exit(0)

    # docs/ 자체 수정은 무시
    if "/docs/" in file_path:
        sys.exit(0)

    # 테스트 파일은 무시
    if "/src/test/" in file_path or file_path.endswith("Test.kt"):
        sys.exit(0)

    messages = []

    # 모듈 문서 리마인더
    module = detect_module(file_path)
    if module and should_remind(session_id, f"module_{module}"):
        mark_reminded(session_id, f"module_{module}")
        doc = MODULE_DOCS[module]
        messages.append(
            f"[{module}] 이 모듈 첫 수정입니다. 먼저 {doc} 를 읽으세요."
        )

    # 레이어 문서 리마인더
    layer = detect_layer(file_path)
    if layer and should_remind(session_id, f"layer_{layer}"):
        mark_reminded(session_id, f"layer_{layer}")
        doc = LAYER_DOCS[layer]
        messages.append(
            f"[{layer}] 이 레이어 첫 수정입니다. 먼저 {doc} 를 읽으세요."
        )

    if messages:
        for msg in messages:
            print(msg, file=sys.stderr)
        sys.exit(2)  # 차단 → 문서 읽은 뒤 재시도

    sys.exit(0)


if __name__ == "__main__":
    main()
