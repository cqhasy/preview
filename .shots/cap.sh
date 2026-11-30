#!/bin/bash
# cap.sh <tab> <name> [extra java props]
pkill -f "peer-review.jar"; sleep 1
export PATH="/opt/homebrew/opt/openjdk@17/bin:$PATH"; cd /Users/hao/preview/peer-review
(java -Dpr.demo=${USER_DEMO:-teacher} -Dpr.demo.tab=$1 $3 -jar target/peer-review.jar > /tmp/pr-ui.log 2>&1 &)
sleep 9
W=$(/Users/hao/preview/.shots/all | grep -v "^$" | grep -E "教师|学生|互评评审|登录" | tail -1 | cut -d'|' -f1)
[ -n "$2" ] && screencapture -x -o -l $W /Users/hao/preview/.shots/$2.png && sips -Z 1600 /Users/hao/preview/.shots/$2.png --out /Users/hao/preview/.shots/$2-s.png >/dev/null
echo "$2 -> $W"
