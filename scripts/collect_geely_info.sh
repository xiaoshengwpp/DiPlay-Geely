#!/bin/bash
# Universal, beginner-friendly, strictly read-only ADB collector for Geely / Galaxy OS / ECARX head units.
# Compatible with macOS default Bash 3.2, Linux Bash, and Windows Git Bash.
# Never modifies, disables, uninstalls, or writes anything on the head unit.

set -u

QUICK_MODE=0
CHECK_ONLY=0
CUSTOM_OUT=""
SERIAL="${ANDROID_SERIAL:-}"
LOGCAT_PID=""
GETEVENT_PID=""
RAW_DIR=""
SHARE_DIR=""
LOCAL_ONLY_DIR=""
OUT_DIR=""

usage() {
  cat <<'EOF'
DiPlay-Geely（2025 款吉利星越 L） 车机只读检查

用途：
  在车辆安全停放并挂入 P 档时，通过 ADB 只读采集车机型号、系统版本、多屏参数、
  音频路由、方向盘按键和导航广播线索，帮助开发者完善适配。

安全承诺：
  - 全程仅执行只读命令，绝不卸载、禁用或修改车机任何应用、权限与系统设置。
  - 默认生成尽量脱敏后的可分享压缩包；如果选择拉取原厂系统安装包用于本地排查，
    会单独隔离在 local_only_do_not_upload/ 目录，绝不会打入分享压缩包。

用法：
  bash scripts/collect_geely_info.sh [选项]

选项：
  --check         仅在本机显示安装前检查结果，不保存采集文件，不安装或授权
  --quick         快速模式：跳过交互问答、动作录制与安装包拉取，约 15 秒采集基础信息
  --out <目录>    指定输出目录（默认：$HOME/geely_car_info_<时间戳>）
  --serial <序列号> 指定多台设备中的某一台 ADB 设备序列号
  -h, --help      显示本帮助信息并退出

示例：
  bash scripts/collect_geely_info.sh --check
  bash scripts/collect_geely_info.sh
  bash scripts/collect_geely_info.sh --quick
EOF
}

while [ $# -gt 0 ]; do
  case "$1" in
    --check)
      CHECK_ONLY=1
      QUICK_MODE=1
      shift
      ;;
    --quick)
      QUICK_MODE=1
      shift
      ;;
    --out)
      if [ $# -lt 2 ]; then
        echo "错误：--out 需要提供一个目录路径。" >&2
        exit 1
      fi
      CUSTOM_OUT="$2"
      shift 2
      ;;
    --serial)
      if [ $# -lt 2 ]; then
        echo "错误：--serial 需要提供一个设备序列号。" >&2
        exit 1
      fi
      SERIAL="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "未知选项：$1" >&2
      echo "运行 bash scripts/collect_geely_info.sh --help 查看说明。" >&2
      exit 1
      ;;
  esac
done

cleanup() {
  if [ -n "$LOGCAT_PID" ]; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
    LOGCAT_PID=""
  fi
  if [ -n "$GETEVENT_PID" ]; then
    kill "$GETEVENT_PID" 2>/dev/null || true
    wait "$GETEVENT_PID" 2>/dev/null || true
    GETEVENT_PID=""
  fi
}

trap cleanup EXIT INT TERM

adb_cmd() {
  if [ -n "$SERIAL" ]; then
    adb -s "$SERIAL" "$@"
  else
    adb "$@"
  fi
}

adb_shell_clean() {
  adb_cmd shell "$@" 2>/dev/null | tr -d '\r'
  return "${PIPESTATUS[0]}"
}

start_live_logcat() {
  out_file="$1"
  if adb_cmd shell "logcat -T 1 -d -v threadtime >/dev/null 2>&1" </dev/null >/dev/null 2>&1; then
    adb_cmd logcat -T 1 -v threadtime > "$out_file" 2>/dev/null &
  else
    adb_cmd logcat -v threadtime > "$out_file" 2>/dev/null &
  fi
  LOGCAT_PID="$!"
}

stop_live_captures() {
  if [ -n "$LOGCAT_PID" ]; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
    LOGCAT_PID=""
  fi
  if [ -n "$GETEVENT_PID" ]; then
    kill "$GETEVENT_PID" 2>/dev/null || true
    wait "$GETEVENT_PID" 2>/dev/null || true
    GETEVENT_PID=""
  fi
}

print_banner() {
  if [ "$CHECK_ONLY" -eq 1 ]; then
    echo "DiPlay-Geely（2025 款吉利星越 L） 安装前检查 · 请停稳并挂 P 挡。本次只读，不安装或授权。"
    return
  fi
  echo "============================================================"
  echo "      DiPlay-Geely（2025 款吉利星越 L） 车机只读环境采集向导"
  echo "============================================================"
  echo "1. 本脚本全程【纯只读】，不会卸载、禁用、写入或修改车机任何设置。"
  echo "2. 请确保车辆【安全停放并挂入 P 档】，切勿在行车途中操作。"
  echo "3. 任何时候按 Ctrl+C 都可以安全退出。"
  echo "============================================================"
  if [ "$QUICK_MODE" -eq 0 ]; then
    printf "确认已安全停车并准备开始，请按【回车】继续..."
    read -r _
  fi
}

check_adb_installed() {
  if ! command -v adb >/dev/null 2>&1; then
    echo ""
    echo "[未检测到 adb 工具] 请先安装 Android Platform-Tools："
    echo "  - macOS：    brew install android-platform-tools"
    echo "  - Ubuntu：   sudo apt install android-tools-adb"
    echo "  - Windows：  下载 Google Android Platform-Tools 并用 Git Bash 运行本脚本"
    exit 1
  fi
}

select_adb_device() {
  if [ -n "$SERIAL" ]; then
    state=$(adb -s "$SERIAL" get-state 2>/dev/null | tr -d '\r')
    if [ "$state" != "device" ]; then
      echo "指定设备未连接或未授权，请检查连接。" >&2
      exit 1
    fi
    echo "已选中指定设备。"
    return
  fi

  while true; do
    dev_lines=$(adb devices 2>/dev/null | tr -d '\r' | sed '1d' | grep -v '^[[:space:]]*$')
    ready_list=$(printf '%s\n' "$dev_lines" | awk '$2 == "device" { print $1 }')
    unauth_list=$(printf '%s\n' "$dev_lines" | awk '$2 == "unauthorized" { print $1 }')

    ready_count=$(printf '%s\n' "$ready_list" | awk 'NF { count++ } END { print count+0 }')
    device_count=$(printf '%s\n' "$dev_lines" | awk 'NF { count++ } END { print count+0 }')
    if [ "$QUICK_MODE" -eq 1 ] && [ "$device_count" -gt 1 ]; then
      echo "检测到多个设备，已停止。请只连接车机，或用 --serial 指定设备。" >&2
      exit 1
    fi

    if [ "$ready_count" -eq 1 ] && [ "$device_count" -eq 1 ]; then
      SERIAL="$ready_list"
      if [ "$CHECK_ONLY" -eq 1 ]; then return; fi
      model=$(adb -s "$SERIAL" shell getprop ro.product.model 2>/dev/null | tr -d '\r')
      echo ""
      echo "已检测到设备：${SERIAL}（型号：${model:-未知}）"
      return
    elif [ "$ready_count" -gt 0 ]; then
      echo ""
      echo "检测到多个设备，请从已授权设备中选择车机。若未列出车机，输入 q 退出。"
      idx=1
      printf '%s\n' "$ready_list" | while IFS= read -r id; do
        m=$(adb -s "$id" shell getprop ro.product.model 2>/dev/null | tr -d '\r')
        echo "  [$idx] $id (${m:-未知型号})"
        idx=$((idx + 1))
      done
      printf "请输入序号（1-%s）：" "$ready_count"
      read -r pick || exit 1
      case "$pick" in
        q|Q) exit 0 ;;
        ''|*[!0-9]*) echo "请输入设备序号或 q。"; continue ;;
      esac
      chosen=$(printf '%s\n' "$ready_list" | awk -v idx="$pick" 'NR == idx')
      if [ -n "$chosen" ]; then
        SERIAL="$chosen"
        echo "已选择设备：$SERIAL"
        return
      fi
      echo "输入无效，请重试。"
      continue
    fi

    if [ -n "$unauth_list" ]; then
      echo "设备尚未授权。请核对车机上的提示是否来自自己的电脑。"
    elif [ "$device_count" -gt 0 ]; then
      echo "设备暂时离线，未读取车机信息。"
    else
      echo "电脑尚未识别到车机调试连接。仅连接同一热点或插上充电线无法确认调试连接。"
    fi

    if [ "$QUICK_MODE" -eq 1 ]; then
      exit 1
    fi
    printf "处理好后按【回车】重试，或输入 q 退出："
    read -r retry_ans || exit 1
    if [ "$retry_ans" = "q" ] || [ "$retry_ans" = "Q" ]; then
      echo "已退出采集，未对车机做任何操作。"
      exit 0
    fi
  done
}

check_geely_head_unit() {
  # Both the 0.2.18 preview and the 0.2.22 mobile app use these installation requirements.
  local package=io.github.xiaoshengwpp.diplay.geely
  local observed=rb-geely-idc20_oneos_kx11-a3-sop_bosch_dev_2026.12.3
  local model builds sdk abis packages size displays
  model=$(adb_shell_clean getprop ro.product.model)
  builds=$(
    adb_shell_clean getprop ro.build.display.id
    adb_shell_clean getprop ro.build.version.incremental
  )
  if printf '%s\n' "$model" | grep -Eiq '(^|[ _-])KX11[_-]A2([ _-]|$)'; then
    echo "识别到 KX11-A2，与目标 A3 不同，具体版本待确认。"
  elif printf '%s\n' "$builds" | grep -Fxiq "$observed"; then
    echo "车机版本与已记录的星越 L 揽星版一致。"
  elif printf '%s\n' "$model" | grep -Eiq '^KX11[_-]A3$'; then
    echo "识别到 KX11-A3，车机软件版本待确认。"
  elif printf '%s\n' "$model" | grep -Eiq '(^|[ _-])KX11([ _-]|$)'; then
    echo "识别到星越 L 车型线索，具体版本待确认。"
  elif [ -z "$1" ]; then
    echo "未识别出目标车机，已停止。确认设备后可用 --serial 指定。" >&2
    return 1
  else
    echo "指定设备的车型待确认。"
  fi

  sdk=$(adb_shell_clean getprop ro.build.version.sdk)
  if ! [[ "$sdk" =~ ^[0-9]+$ ]]; then
    echo "系统版本未知。"
  elif [ "$sdk" -ge 25 ]; then
    echo "系统版本满足最低要求（API ${sdk}）。"
  else
    echo "系统版本低于最低要求（API ${sdk}，需要 25 或更高）。"
  fi
  abis=$(adb_shell_clean getprop ro.product.cpu.abilist)
  case ",$abis," in
    *,arm64-v8a,*|*,armeabi-v7a,*|*,x86_64,*) echo "处理器架构匹配。" ;;
    ,,|*,unknown,*|*[!a-zA-Z0-9_,-]*) echo "处理器架构未知。" ;;
    *) echo "处理器架构不匹配。" ;;
  esac

  # Include retained app data. The package-manager filter is a substring search.
  if ! packages=$(adb_shell_clean pm list packages -u "$package"); then
    echo "无法确认是否已有同名应用，请勿覆盖。"
  elif printf '%s\n' "$packages" | grep -Fxq "package:$package"; then
    echo "发现吉利版应用或保留数据，请勿覆盖。"
  elif printf '%s\n' "$packages" | grep -Evq '^(package:[a-zA-Z0-9_.]+)?$'; then
    echo "无法确认是否已有同名应用，请勿覆盖。"
  else
    echo "未查到同名应用记录。"
  fi

  size=$(adb_shell_clean wm size | sed -nE 's/^Physical size: ([0-9]+x[0-9]+)$/\1/p')
  displays=$(adb_shell_clean dumpsys display | sed -nE 's/^[[:space:]]*Logical Displays: size=([0-9]+)$/\1/p')
  echo "默认屏分辨率 ${size:-未知}，系统报告的逻辑屏幕数 ${displays:-未知}。"
  echo "以上信息不能确认车机允许安装，也不能确认副驾屏、仪表或抬头显示可用。"
}

collect_user_notes() {
  note_file="$RAW_DIR/vehicle_note.txt"
  if [ "$QUICK_MODE" -eq 1 ]; then
    printf "mode=quick\n" > "$note_file"
    return
  fi
  echo ""
  echo "---------- 车型与现象备注（全部可直接回车跳过）----------"
  printf "1/3 车型/年款/配置（例如：2025款 星越L 揽星）："
  read -r car_trim
  printf "2/3 车机系统与版本号（例如：银河OS 2.5.0，不知道留空）："
  read -r os_ver
  printf "3/3 当前想反馈的问题或测试目标（例如：确认三联屏/HUD/方控）："
  read -r user_goal
  {
    echo "collected_at=$(date '+%Y-%m-%d %H:%M:%S %z')"
    echo "car_trim=${car_trim:-未填写}"
    echo "os_version=${os_ver:-未填写}"
    echo "goal_or_issue=${user_goal:-未填写}"
  } > "$note_file"
}

run_static_collection() {
  echo ""
  echo "========== 阶段 1/4：采集基础静态环境（约 15 秒）=========="
  echo "[1/10] 读取系统属性 (getprop)..."
  adb_shell_clean getprop > "$RAW_DIR/getprop.txt"

  echo "[2/10] 读取分辨率与 DPI..."
  {
    echo "=== wm size ==="
    adb_shell_clean wm size
    echo "=== wm density ==="
    adb_shell_clean wm density
  } > "$RAW_DIR/display_basic.txt"

  echo "[3/10] 读取多屏显示信息 (dumpsys display)..."
  adb_shell_clean dumpsys display > "$RAW_DIR/dumpsys_display.txt"

  echo "[4/10] 读取窗口与安全区信息 (dumpsys window displays)..."
  adb_shell_clean dumpsys window displays > "$RAW_DIR/dumpsys_window.txt"

  echo "[5/10] 读取音频通道状态 (dumpsys audio)..."
  adb_shell_clean dumpsys audio > "$RAW_DIR/dumpsys_audio.txt"

  echo "[6/10] 读取视频编解码器列表 (dumpsys media.codec)..."
  adb_shell_clean dumpsys media.codec > "$RAW_DIR/dumpsys_codec.txt"

  echo "[7/10] 读取媒体会话状态 (dumpsys media_session)..."
  adb_shell_clean dumpsys media_session > "$RAW_DIR/dumpsys_media_session.txt"

  echo "[8/10] 读取系统服务列表..."
  adb_shell_clean service list > "$RAW_DIR/services_all.txt"
  grep -iE "dim|navi|geely|ecarx|input|media|car|auto|hud|cluster|audio|voice|hicar|carlink|flyme|oneos|bt|bluetooth|wifi" \
    "$RAW_DIR/services_all.txt" > "$RAW_DIR/services_key.txt" || true

  echo "[9/10] 查询常见车厂输入/媒体/仪表服务状态（只读）..."
  {
    for svc in com.geely.inputservice com.ecarx.mediacenter com.geely.hicar com.autolink.diminteraction; do
      echo "=== dumpsys activity services $svc ==="
      adb_shell_clean dumpsys activity services "$svc"
    done
  } > "$RAW_DIR/services_vendor_detail.txt"

  echo "[10/10] 读取已安装应用包名清单..."
  adb_shell_clean pm list packages -f > "$RAW_DIR/packages_all.txt"
  grep -iE "ecarx|geely|launcher|systemui|dim|hud|cluster|gesture|mediacenter|carlink|hicar|autonavi|amap|baidu|voice|vr|carservice|oneos|flyme|autolink|desay|audio|media|bt|phone|bluetooth" \
    "$RAW_DIR/packages_all.txt" > "$RAW_DIR/packages_key.txt" || true

  echo "基础静态信息采集完成。"
}

run_interactive_recordings() {
  if [ "$QUICK_MODE" -eq 1 ]; then
    return
  fi

  echo ""
  echo "========== 阶段 2/4：可选交互动作录制 =========="
  echo "说明：接下来会按步骤录制【三指飞屏】【HUD/仪表导航】【方向盘按键】日志。"
  echo "      每一步都可以输入 s 跳过；如果时间紧张，也可以现在全部跳过。"
  printf "是否进行交互动作录制？[Y/n]："
  read -r do_rec
  case "$do_rec" in
    n|N)
      echo "已跳过全部交互动作录制。"
      return
      ;;
  esac

  echo ""
  echo "--- [2A] 多屏 / 三指飞屏录制 ---"
  echo "请先在车机上打开原车地图，或停留在支持飞屏的界面。"
  printf "准备好后按【回车】开始录制（输入 s 跳过本步）："
  read -r ans
  if [ "$ans" != "s" ] && [ "$ans" != "S" ]; then
    adb_shell_clean dumpsys activity activities > "$RAW_DIR/action_swipe_activities_before.txt"
    start_live_logcat "$RAW_DIR/action_swipe_logcat.txt"
    echo ">>> 正在录制... 请在车机上执行一次【三指飞屏】（飞出后再飞回），完成后按【回车】停止："
    read -r _
    stop_live_captures
    adb_shell_clean dumpsys activity activities > "$RAW_DIR/action_swipe_activities_after.txt"
    echo "三指飞屏录制完成。"
  else
    echo "已跳过三指飞屏录制。"
  fi

  echo ""
  echo "--- [2B] HUD 抬头显示与仪表导航录制 ---"
  echo "请在车机原车地图选好一个附近目的地（准备点“开始导航”或“模拟导航”）。"
  printf "准备好后按【回车】开始录制（输入 s 跳过本步）："
  read -r ans
  if [ "$ans" != "s" ] && [ "$ans" != "S" ]; then
    start_live_logcat "$RAW_DIR/action_hud_logcat.txt"
    echo ">>> 正在录制... 请点击【开始导航】，等待 HUD / 仪表出现转向箭头约 5 秒后按【回车】停止："
    read -r _
    stop_live_captures
    adb_shell_clean dumpsys activity broadcasts > "$RAW_DIR/action_hud_broadcasts.txt"
    echo "HUD / 仪表导航录制完成。"
  else
    echo "已跳过 HUD / 仪表导航录制。"
  fi

  echo ""
  echo "--- [2C] 方向盘方控按键录制 ---"
  echo "请让车机处于播放音乐界面（本机音乐或任意蓝牙/媒体界面均可）。"
  printf "准备好后按【回车】开始录制（输入 s 跳过本步）："
  read -r ans
  if [ "$ans" != "s" ] && [ "$ans" != "S" ]; then
    adb_cmd shell "getevent -lt" </dev/null > "$RAW_DIR/action_keys_getevent.txt" 2>/dev/null &
    GETEVENT_PID="$!"
    start_live_logcat "$RAW_DIR/action_keys_logcat.txt"
    echo ">>> 正在录制... 请每隔约 2 秒按顺序点按方向盘按键："
    echo "    【下一曲 -> 上一曲 -> 静音 -> 短按语音 -> 长按语音 -> 电话】（没有的按键跳过）"
    printf "全部按完后按【回车】停止："
    read -r _
    stop_live_captures
    adb_shell_clean dumpsys media_session > "$RAW_DIR/action_keys_media_session.txt"
    echo "方向盘按键录制完成。"
  else
    echo "已跳过方向盘按键录制。"
  fi
}

run_optional_apk_pull() {
  if [ "$QUICK_MODE" -eq 1 ]; then
    return
  fi

  echo ""
  echo "========== 阶段 3/4：进阶可选（拉取原厂框架与相关 APK，默认跳过）=========="
  echo "注意：拉取的原厂 JAR / APK 文件【仅供本地分析】，绝对不要上传到公开 Issue 或群聊！"
  echo "      它们会保存在独立的 local_only_do_not_upload/ 目录，绝不会打进分享压缩包。"
  printf "是否拉取只读原厂框架 JAR 与核心系统 APK？[y/N]："
  read -r do_pull
  case "$do_pull" in
    y|Y) ;;
    *)
      echo "已跳过原厂包拉取。"
      return
      ;;
  esac

  mkdir -p "$LOCAL_ONLY_DIR/framework_jars" "$LOCAL_ONLY_DIR/apks"
  echo "正在检索并拉取框架 JAR..."
  adb_shell_clean "find /system/framework /system_ext/framework /vendor/framework -maxdepth 2 \( -iname '*ecarx*' -o -iname '*adapt*' -o -iname '*geely*' -o -iname '*car*' -o -iname '*dim*' -o -iname '*oneos*' -o -iname '*flyme*' \) 2>/dev/null" | while IFS= read -r jar_path; do
    [ -z "$jar_path" ] && continue
    echo "  拉取：$jar_path"
    adb_cmd pull "$jar_path" "$LOCAL_ONLY_DIR/framework_jars/" >/dev/null 2>&1 || true
  done

  echo "正在拉取关键系统 APK（仅只读复制）..."
  if [ -f "$RAW_DIR/packages_key.txt" ]; then
    while IFS= read -r line; do
      apk_path=$(printf '%s\n' "$line" | sed -E 's/^package:(.*)=[^=]+$/\1/')
      pkg_name=$(printf '%s\n' "$line" | sed -E 's/^.*=([^=]+)$/\1/')
      case "$pkg_name" in
        *launcher*|*systemui*|*dim*|*hud*|*cluster*|*gesture*|*mediacenter*|*carlink*|*autonavi*|*amap*|*inputservice*)
          echo "  拉取：$pkg_name"
          adb_cmd pull "$apk_path" "$LOCAL_ONLY_DIR/apks/${pkg_name}.apk" >/dev/null 2>&1 || true
          ;;
      esac
    done < "$RAW_DIR/packages_key.txt"
  fi
  echo "本地分析文件已保存在：${LOCAL_ONLY_DIR}（若系统 APK 缺少 classes.dex，可按需排查车机同目录 oat/）"
}

get_prop_value() {
  key="$1"
  grep "^\[$key\]:" "$RAW_DIR/getprop.txt" 2>/dev/null | head -n 1 | sed -E 's/^\[[^]]+\]: \[(.*)\]$/\1/'
}

generate_summary_and_privacy() {
  echo ""
  echo "========== 阶段 4/4：生成摘要、基础脱敏副本与分享包 =========="

  summary_file="$RAW_DIR/SUMMARY.txt"
  checklist_file="$SHARE_DIR/PRIVACY_CHECKLIST.txt"

  {
    echo "=== DiPlay-Geely（2025 款吉利星越 L） 车机环境采集摘要 ==="
    echo "采集时间：$(date '+%Y-%m-%d %H:%M:%S %z')"
    if [ -f "$RAW_DIR/vehicle_note.txt" ]; then
      echo ""
      echo "--- 车主备注 ---"
      cat "$RAW_DIR/vehicle_note.txt"
    fi
    echo ""
    echo "--- 基础硬件与系统（脱敏前原始字段会在 shareable_redacted/ 中自动遮盖敏感项）---"
    echo "ro.product.brand=$(get_prop_value ro.product.brand)"
    echo "ro.product.manufacturer=$(get_prop_value ro.product.manufacturer)"
    echo "ro.product.model=$(get_prop_value ro.product.model)"
    echo "ro.product.name=$(get_prop_value ro.product.name)"
    echo "ro.product.device=$(get_prop_value ro.product.device)"
    echo "ro.build.version.release=$(get_prop_value ro.build.version.release)"
    echo "ro.build.version.sdk=$(get_prop_value ro.build.version.sdk)"
    echo "ro.product.cpu.abi=$(get_prop_value ro.product.cpu.abi)"
    echo "ro.product.cpu.abilist=$(get_prop_value ro.product.cpu.abilist)"
    echo "ro.build.display.id=$(get_prop_value ro.build.display.id)"
    echo "ro.build.version.incremental=$(get_prop_value ro.build.version.incremental)"
    echo ""
    echo "--- 屏幕与分辨率 ---"
    cat "$RAW_DIR/display_basic.txt" 2>/dev/null || true
    grep -iE "DisplayDeviceInfo|mDisplayId|Display [0-9]+:" "$RAW_DIR/dumpsys_display.txt" 2>/dev/null | head -n 15 || true
    echo ""
    echo "--- 硬件视频解码器线索 ---"
    grep -iE "c2\.qti|omx\.qcom|avc|hevc" "$RAW_DIR/dumpsys_codec.txt" 2>/dev/null | head -n 15 || true
    echo ""
    echo "--- 关键厂商服务线索 ---"
    cat "$RAW_DIR/services_key.txt" 2>/dev/null | head -n 30 || true
    echo ""
    echo "--- 录制文件行数统计 ---"
    for f in action_swipe_logcat.txt action_hud_logcat.txt action_keys_getevent.txt action_keys_logcat.txt; do
      if [ -f "$RAW_DIR/$f" ]; then
        lines=$(wc -l < "$RAW_DIR/$f" | tr -d ' ')
        echo "$f: $lines 行"
      else
        echo "$f: 未录制"
      fi
    done
    if [ -f "$RAW_DIR/action_keys_getevent.txt" ]; then
      ge_lines=$(wc -l < "$RAW_DIR/action_keys_getevent.txt" | tr -d ' ')
      kl_lines=$(wc -l < "$RAW_DIR/action_keys_logcat.txt" 2>/dev/null | tr -d ' ')
      if [ "$ge_lines" -eq 0 ] && [ "${kl_lines:-0}" -gt 0 ]; then
        echo "提示：action_keys_getevent.txt 为 0 行而 logcat 有内容属于正常现象，说明方控可能走车机内部服务协议。"
      fi
    fi
  } > "$summary_file"

  if command -v python3 >/dev/null 2>&1; then
    python3 - "$RAW_DIR" "$SHARE_DIR" <<'PYEOF'
import pathlib, re, sys

raw_dir = pathlib.Path(sys.argv[1])
share_dir = pathlib.Path(sys.argv[2])

SENSITIVE_KEYS = re.compile(
    r"(?i)^(\s*(?:\[)?(?:[^:=\]]*(?:serialno|serial|imei|imsi|iccid|meid|vin|password|passwd|psk|token|secret|ssid|bssid|macaddr|wifi\.ap)[^:=\]]*)(?:\])?\s*[:=]\s*)(.+)$"
)
MAC_RE = re.compile(r"\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\b")
IPV4_RE = re.compile(r"\b(?:(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\b")
IPV6_RE = re.compile(r"\b(?:[0-9A-Fa-f]{1,4}:){3,7}[0-9A-Fa-f:]{1,4}\b")
EMAIL_RE = re.compile(r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b")
CN_PHONE_RE = re.compile(r"(?<!\d)(1[3-9]\d{9})(?!\d)")
# Vendor identifiers may appear inside a property, JSON or a prefixed log message.
GEELY_ID_RE = re.compile(r"ihuid|xdsn", re.IGNORECASE)
VIN_INLINE_RE = re.compile(r"(?i)\b(vin\s*[:=]\s*)([A-HJ-NPR-Z0-9]{17})\b")

def mask_ip(m):
    ip = m.group(0)
    if ip in ("127.0.0.1", "0.0.0.0", "255.255.255.0", "255.255.255.255"):
        return ip
    return "<REDACTED_IP>"

def redact_text(text):
    out_lines = []
    for line in text.splitlines(keepends=True):
        if GEELY_ID_RE.search(line):
            out_lines.append("<REDACTED_GEELY_ID>\n")
            continue
        m = SENSITIVE_KEYS.match(line.rstrip("\r\n"))
        if m:
            eol = "\n" if line.endswith("\n") else ""
            line = m.group(1) + "<REDACTED>" + eol
        line = VIN_INLINE_RE.sub(r"\1<REDACTED_VIN>", line)
        line = MAC_RE.sub("<REDACTED_MAC>", line)
        line = IPV4_RE.sub(mask_ip, line)
        line = IPV6_RE.sub("<REDACTED_IPV6>", line)
        line = EMAIL_RE.sub("<REDACTED_EMAIL>", line)
        line = CN_PHONE_RE.sub("<REDACTED_PHONE>", line)
        out_lines.append(line)
    return "".join(out_lines)

for p in sorted(raw_dir.glob("*.txt")):
    (share_dir / p.name).write_text(redact_text(p.read_text(errors="replace")), encoding="utf-8")
PYEOF
  else
    for p in "$RAW_DIR"/*.txt; do
      [ -f "$p" ] || continue
      base=$(basename "$p")
      sed -E \
        -e 's/.*([Ii][Hh][Uu][Ii][Dd]|[Xx][Dd][Ss][Nn]).*/<REDACTED_GEELY_ID>/' \
        -e 's/([Ss][Ee][Rr][Ii][Aa][Ll][Nn][Oo]|[Ii][Mm][Ee][Ii]|[Ii][Mm][Ss][Ii]|[Ii][Cc][Cc][Ii][Dd]|[Vv][Ii][Nn]|[Pp][Aa][Ss][Ss][Ww][Oo][Rr][Dd]|[Pp][Ss][Kk]|[Tt][Oo][Kk][Ee][Nn]|[Ss][Ee][Cc][Rr][Ee][Tt]|[Ss][Ss][Ii][Dd])([^:=]*[:=][[:space:]]*).*/\1\2<REDACTED>/g' \
        -e 's/[0-9A-Fa-f]{2}([:-][0-9A-Fa-f]{2}){5}/<REDACTED_MAC>/g' \
        "$p" > "$SHARE_DIR/$base"
    done
  fi

  cat <<'EOF' > "$checklist_file"
=== 上传公开 Issue 前人工隐私复查清单 ===

本工具已尽力对常见序列号、MAC、IP、邮箱、手机号、SSID/密码与 VIN 字段做了基础自动脱敏，
但【无法保证识别所有车机厂商私有字段】。在把 shareable_redacted/ 内的文件或压缩包
发到 GitHub Issues 之前，请务必自己打开确认以下内容已彻底移除：

1. 车架号（VIN）、车牌号、车主姓名/账号/邮箱、手机号、家庭/公司地址、导航历史路线与定位坐标；
2. 热点名称（SSID）、Wi-Fi 密码、Token、配对记录、调试密钥；
3. 截图或日志里如出现个人蓝牙设备名（如“张三的 iPhone”），也请一并替换为“iPhone”；
4. 如果你执行了阶段 3 拉取了 local_only_do_not_upload/ 下的原厂 JAR / APK，请绝对不要上传它们。
EOF

  ts=$(date '+%Y%m%d_%H%M%S')
  archive_path="$OUT_DIR/geely_info_shareable_${ts}.tar.gz"
  if command -v tar >/dev/null 2>&1; then
    # Keep macOS extended attributes and AppleDouble sidecars out of the shareable archive.
    COPYFILE_DISABLE=1 tar -czf "$archive_path" -C "$OUT_DIR" "shareable_redacted" 2>/dev/null || true
  fi

  echo ""
  echo "============================================================"
  echo "采集全部完成！"
  echo "1. 可先阅读摘要：      $SHARE_DIR/SUMMARY.txt"
  echo "2. 隐私复查清单：      $checklist_file"
  if [ -f "$archive_path" ]; then
    echo "3. 可分享压缩包：      $archive_path"
  else
    echo "3. 可分享目录：        $SHARE_DIR"
  fi
  echo "4. 原始未脱敏目录：    $RAW_DIR （仅供本地留存，勿直接上传）"
  if [ -d "$LOCAL_ONLY_DIR" ]; then
    echo "5. 本地原厂包目录：    $LOCAL_ONLY_DIR （绝勿上传）"
  fi
  echo ""
  echo "温馨提示：后续如要在车机上测试有线 USB CarPlay，记得先关闭车机 ADB 调试开关。"
  echo "============================================================"
}

main() {
  local requested_serial="$SERIAL"
  print_banner
  check_adb_installed
  select_adb_device
  if [ "$CHECK_ONLY" -eq 1 ]; then
    check_geely_head_unit "$requested_serial"
    return
  fi

  if [ -n "$CUSTOM_OUT" ]; then
    OUT_DIR="$CUSTOM_OUT"
  else
    OUT_DIR="$HOME/geely_car_info_$(date '+%Y%m%d_%H%M%S')"
  fi
  RAW_DIR="$OUT_DIR/raw_unredacted"
  SHARE_DIR="$OUT_DIR/shareable_redacted"
  LOCAL_ONLY_DIR="$OUT_DIR/local_only_do_not_upload"

  mkdir -p "$RAW_DIR" "$SHARE_DIR"

  collect_user_notes
  run_static_collection
  run_interactive_recordings
  run_optional_apk_pull
  generate_summary_and_privacy
}

main
