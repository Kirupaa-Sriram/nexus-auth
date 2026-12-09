#!/usr/bin/env bash
# End-to-end check against a RUNNING stack (dev override recommended):
# register -> login -> notes CRUD -> tags/search -> attachments -> auth boundaries -> refresh rotation + replay detection.
set -uo pipefail
AUTH=${AUTH_URL:-http://localhost:9000}
NOTES=${NOTES_URL:-http://localhost:8081}
EMAIL="smoke-$(date +%s)@example.com"
PASS="Passw0rd-$(date +%s)"
ok=0; bad=0
J='Content-Type: application/json'

check() { if [ "$2" = "$3" ]; then echo "  ok    $1"; ok=$((ok+1)); else echo "  FAIL  $1 (expected $2, got $3)"; bad=$((bad+1)); fi; }
field() { grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4; }
code()  { curl -s -o /dev/null -w '%{http_code}' "$@"; }

echo "== auth-server"
check "register"                 201 "$(code -X POST $AUTH/api/auth/register -H "$J" -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}")"
LOGIN=$(curl -s -X POST $AUTH/api/auth/login -H "$J" -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}")
AT=$(echo "$LOGIN" | field accessToken); RT=$(echo "$LOGIN" | field refreshToken)
check "login returns tokens"     yes "$([ -n "$AT" ] && [ -n "$RT" ] && echo yes || echo no)"
echo "  token scope claim: $(echo "$AT" | cut -d. -f2 | tr '_-' '/+' | base64 -d 2>/dev/null | grep -o '"scope":"[^"]*"')"
H="Authorization: Bearer $AT"

echo "== notes: CRUD, tags, search"
check "no token -> 401"          401 "$(code $NOTES/api/notes)"
check "list with login token"    200 "$(code $NOTES/api/notes -H "$H")"      # was 403 before the scope fix
CREATED=$(curl -s -X POST $NOTES/api/notes -H "$H" -H "$J" -d '{"title":"Sprint planning","content":"Discuss the roadmap","tags":["Work","planning"]}')
NID=$(echo "$CREATED" | field id)
check "create note"              yes "$([ -n "$NID" ] && echo yes || echo no)"
check "get note"                 200 "$(code $NOTES/api/notes/$NID -H "$H")"
check "tags normalised"          yes "$(echo "$CREATED" | grep -q '"tags":\["planning","work"\]' && echo yes || echo no)"
check "search by text"           yes "$(curl -s "$NOTES/api/notes/search?q=ROADMAP" -H "$H" | grep -q 'Sprint planning' && echo yes || echo no)"
check "search by tag"            yes "$(curl -s "$NOTES/api/notes/search?tag=work" -H "$H" | grep -q 'Sprint planning' && echo yes || echo no)"
check "search no match"          yes "$(curl -s "$NOTES/api/notes/search?q=zzzz-nothing" -H "$H" | grep -q 'Sprint planning' && echo no || echo yes)"
check "update note"              200 "$(code -X PUT $NOTES/api/notes/$NID -H "$H" -H "$J" -d '{"title":"Sprint planning v2","content":"Updated"}')"
check "bad tag -> 400"           400 "$(code -X POST $NOTES/api/notes -H "$H" -H "$J" -d '{"title":"x","tags":["has space"]}')"

echo "== notes: attachments (S3 / LocalStack)"
TMP=$(mktemp); printf 'hello attachment' > "$TMP"
UP=$(curl -s -X POST $NOTES/api/notes/$NID/attachments -H "$H" -F "file=@$TMP;type=text/plain;filename=hello.txt")
AID=$(echo "$UP" | field id)
check "upload attachment"        yes "$([ -n "$AID" ] && echo yes || echo no)"
check "list attachments"         200 "$(code $NOTES/api/notes/$NID/attachments -H "$H")"
check "download round-trip"      "hello attachment" "$(curl -s $NOTES/api/notes/$NID/attachments/$AID -H "$H")"
check "disallowed type -> 415"   415 "$(code -X POST $NOTES/api/notes/$NID/attachments -H "$H" -F "file=@$TMP;type=application/zip")"
check "delete attachment"        204 "$(code -X DELETE $NOTES/api/notes/$NID/attachments/$AID -H "$H")"
rm -f "$TMP"

echo "== isolation: another user cannot see this note"
OTHER="other-$(date +%s)@example.com"
curl -s -o /dev/null -X POST $AUTH/api/auth/register -H "$J" -d "{\"email\":\"$OTHER\",\"password\":\"$PASS\"}"
AT2=$(curl -s -X POST $AUTH/api/auth/login -H "$J" -d "{\"email\":\"$OTHER\",\"password\":\"$PASS\"}" | field accessToken)
check "other user -> 404"        404 "$(code $NOTES/api/notes/$NID -H "Authorization: Bearer $AT2")"
check "non-admin on admin route" 403 "$(code $NOTES/api/notes/admin/all -H "$H")"

echo "== refresh token rotation + replay detection"
R2=$(curl -s -X POST $AUTH/api/auth/refresh -H "$J" -d "{\"refreshToken\":\"$RT\"}"); RT2=$(echo "$R2" | field refreshToken)
check "refresh rotates"          yes "$([ -n "$RT2" ] && [ "$RT2" != "$RT" ] && echo yes || echo no)"
check "old token replay -> 401"  401 "$(code -X POST $AUTH/api/auth/refresh -H "$J" -d "{\"refreshToken\":\"$RT\"}")"
check "family revoked -> 401"    401 "$(code -X POST $AUTH/api/auth/refresh -H "$J" -d "{\"refreshToken\":\"$RT2\"}")"

echo "== cleanup"
check "delete note"              204 "$(code -X DELETE $NOTES/api/notes/$NID -H "$H")"
check "note gone"                404 "$(code $NOTES/api/notes/$NID -H "$H")"

echo; echo "passed=$ok failed=$bad"; [ "$bad" -eq 0 ]
