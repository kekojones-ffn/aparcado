#!/usr/bin/env bash
# Sube el código y publica la release v1.N o v1.N.C con el APK. Uso: ./publicar.sh
# Las novedades salen del apartado de esa versión en novedades/en.txt y novedades/es.txt.
# El token sale de .env (GITHUB_TOKEN=...) y nunca se imprime ni aparece en los argumentos de un proceso.
set -euo pipefail
cd "$(dirname "$0")"
set +x
if [ -z "${GITHUB_TOKEN:-}" ] && [ -f .env ]; then
  chmod 600 .env # solo tu usuario puede leerlo y editarlo
  GITHUB_TOKEN=$(sed -n 's/^GITHUB_TOKEN=//p' .env | tail -1 | tr -d "\"' \r")
fi
[ -n "${GITHUB_TOKEN:-}" ] || { echo "Falta el token: pégalo en .env detrás de GITHUB_TOKEN="; exit 1; }
export GITHUB_TOKEN
REPO=kekojones-ffn/aparcado
TAG="v$(sed -n 's/^VERSION=//p' compilar.sh)"
novedades() { awk -v t="# ${TAG#v}" '/^# /{d=($0==t);next} d&&NF{sub(/^## (Novedad|New)$/,"\n### 🟢 &");sub(/^## (Corregido|Fixed)$/,"\n### 🟡 &");sub(/^## (Eliminado|Removed)$/,"\n### 🔴 &");sub(/ ## /," ");if(split($0,p," [|] ")==3)$0="- **"p[2]":** "p[3];print}' "novedades/$1.txt" | sed '/./,$!d'; }
EN=$(novedades en); ES=$(novedades es)
[ -n "$EN" ] && [ -n "$ES" ] || { echo "Faltan las novedades de $TAG en inglés o en español"; exit 1; }
NOTAS=$(printf '## English\n\n%s\n\n## Español\n\n%s\n' "$EN" "$ES")
[ -z "$(git status --porcelain)" ] || { echo "Hay cambios sin confirmar en git"; exit 1; }
api() { curl -fsS -H @<(printf 'Authorization: Bearer %s\n' "$GITHUB_TOKEN") -H 'Accept: application/vnd.github+json' "$@"; }
if curl -fsS -o /dev/null "https://api.github.com/repos/$REPO/releases/tags/$TAG" 2>/dev/null; then
  echo "$TAG ya está publicada: aumenta VERSION en compilar.sh"; exit 1
fi
./compilar.sh
APK="aparcado-${TAG#v}.apk"
# La descarga de la portada apunta al archivo con el número de esta versión.
sed -i -E "s#releases/(latest/download/aparcado|download/v[0-9.]+/aparcado-[0-9.]+)\.apk#releases/download/$TAG/$APK#g" README.md README.es.md
git diff --quiet || git commit -qam "Portada: descarga de la ${TAG#v}"
git -c credential.helper= -c credential.helper='!f() { echo username=x-access-token; echo "password=$GITHUB_TOKEN"; }; f' \
  push "https://github.com/$REPO.git" HEAD:main
# Primero en borrador: así nadie recibe el aviso antes de que el APK esté subido.
ID=$(jq -n --arg t "$TAG" --arg n "$NOTAS" '{tag_name:$t,target_commitish:"main",name:("Aparcado "+$t[1:]),body:$n,draft:true}' |
  api -X POST "https://api.github.com/repos/$REPO/releases" -d @- | jq -r .id)
# aparcado.apk va también sin número: es el único nombre que buscan la 1.12.3 y anteriores para actualizarse.
for N in "$APK" aparcado.apk; do
  api -X POST -H 'Content-Type: application/vnd.android.package-archive' --data-binary @aparcado.apk \
    "https://uploads.github.com/repos/$REPO/releases/$ID/assets?name=$N" | jq -r '.name+" "+.state'
done
api -X PATCH "https://api.github.com/repos/$REPO/releases/$ID" -d '{"draft":false,"make_latest":"true"}' | jq -r .html_url
