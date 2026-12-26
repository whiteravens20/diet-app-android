#!/usr/bin/env bash
# Starts a diet-app instance for the screens' tests on an emulator: the API and the worker
# of the version contract/diet-app.env names (its image by digest; the compose file and the
# settings template of its commit), or of the commit given with an image built here under the
# tag given, with secrets made for this run and the API published on 127.0.0.1:4000, which an
# emulator reaches as 10.0.2.2:4000. Then it loads the catalogue through the admin API, as an
# administrator does after an installation, so that plans can be made.
#
# Before the worker starts it makes two accounts whose notifications the screens' tests read, and
# names them in the instrumentation arguments `notifiedEmail` and `notifiedPassword`, and
# `phoneEmail` and `phonePassword`
# (`$NOTIFIED_ACCOUNT` in the job's environment, or printed outside CI): two profiles, Ala and Ola,
# each favouring an ingredient no catalogue has. The worker's first pass reminds both to log a
# weight, and the catalogue update takes the ingredient away and asks both to review their
# preferences. A third account, `waterEmail` and `waterPassword`, lives in a time zone where it is
# two in the afternoon, with a profile reminded to drink that has drunk nothing: the worker's
# first pass reminds it to drink. A fourth and a fifth, `diaryEmail` and `diaryPassword`, and
# `diaryPhoneEmail` and `diaryPhonePassword`, live in a time zone where it is nine in the evening,
# each with two profiles, Ala and Ola, reminded at six to write the day down and nothing written:
# the worker's first pass reminds each of them.
#
# The operator's AI provider is an Ollama server at the address the settings template gives, where
# nothing answers: the journeys choose it and read what it allows, and none waits for a model. The
# template names no provider, so it is set here. Every account the tests make may use it, and none
# counts as new: the journeys switch fresh accounts to it, and what the operator allows them is not
# what they test.
#
# Usage: .github/scripts/start-diet-app.sh <empty directory> [<commit> <tag of an image built here>]
# `docker compose --env-file .env -f docker-compose.yml -f api-port.yml logs` in that
# directory shows what the instance did.
set -euo pipefail

# shellcheck source=contract/diet-app.env
. "$(dirname "$0")/../../contract/diet-app.env"

dir=$1
DIET_APP_COMMIT=${2:-$DIET_APP_COMMIT}
DIET_APP_IMAGE_TAG=${3:-$DIET_APP_IMAGE_TAG}
mkdir -p "$dir"
cd "$dir"

# A file of diet-app at that commit, with what else curl is told. GitHub answers with an error now and then, for longer
# than half a minute at times: it is asked again for two.
file_of() {
  curl -fsSL --retry 12 --retry-delay 10 --retry-all-errors "${@:2}" \
    "https://raw.githubusercontent.com/whiteravens20/diet-app/$DIET_APP_COMMIT/$1"
}
file_of infra/docker-compose.prod.yml -o docker-compose.yml
file_of .env.example -o .env.example

admin_password=$(openssl rand -hex 16)
sed -e "s|^JWT_ACCESS_SECRET=.*|JWT_ACCESS_SECRET=$(openssl rand -hex 32)|" \
    -e "s|^AI_KEY_ENCRYPTION_SECRET=.*|AI_KEY_ENCRYPTION_SECRET=$(openssl rand -hex 32)|" \
    -e "s|^DATA_ENCRYPTION_SECRET=.*|DATA_ENCRYPTION_SECRET=$(openssl rand -hex 32)|" \
    -e "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$(openssl rand -hex 16)|" \
    -e "s|^POSTGRES_APP_PASSWORD=.*|POSTGRES_APP_PASSWORD=$(openssl rand -hex 16)|" \
    -e "s|^ADMIN_PASSWORD=.*|ADMIN_PASSWORD=$admin_password|" \
    -e "s|^IMAGE_TAG=.*|IMAGE_TAG=$DIET_APP_IMAGE_TAG|" \
    -e "s|^AI_ADMIN_ACCESS=.*|AI_ADMIN_ACCESS=everyone|" \
    -e "s|^AI_ADMIN_NEW_ACCOUNT_DAYS=.*|AI_ADMIN_NEW_ACCOUNT_DAYS=0|" \
    -e "s|^AI_DEFAULT_PROVIDER=.*|AI_DEFAULT_PROVIDER=ollama|" \
    -e "s|^AI_DEFAULT_MODEL=.*|AI_DEFAULT_MODEL=llama3.1:8b|" \
    -e "s|^OPEN_FOOD_FACTS_URL=.*|OPEN_FOOD_FACTS_URL=http://127.0.0.1:9|" \
    .env.example > .env

cat > api-port.yml <<'YAML'
services:
  api:
    ports:
      - '127.0.0.1:4000:4000'
YAML

files=(-f docker-compose.yml -f api-port.yml)
if [ -n "${3:-}" ]; then
  # The compose file pulls the application's image every time; one built here is not in the
  # registry, so the services that run it take it as it is.
  docker compose --env-file .env -f docker-compose.yml config --format json |
    jq '{services: (.services | with_entries(select(.value.image // "" | startswith("ghcr.io/whiteravens20/diet-app:")) | .value = {pull_policy: "never"}))}' \
    > local-image.yml
  files+=(-f local-image.yml)
fi
compose() { docker compose --env-file .env "${files[@]}" "$@"; }
# The API first, with what it waits for, and the worker once the API is up: the two created at
# once over the same data volume have failed in Docker with "mkdir …/recipes: file exists".
compose up -d api

# localhost rather than 127.0.0.1: curl sends the admin session's cookie over plain HTTP
# to localhost only.
api=http://localhost:4000/api
for _ in $(seq 1 90); do
  curl -fsS "$api/health" > /dev/null 2>&1 && break
  sleep 2
done
if ! curl -fsS "$api/health" > /dev/null; then
  compose ps
  compose logs --no-color --tail 80 api
  echo "::error::The API did not come up."
  exit 1
fi

# The products the journeys look for, in the table an import fills: no journey leaves the instance,
# whose Open Food Facts is an address where nothing answers.
file_of apps/web/e2e/products.sql |
  compose exec -T postgres psql -U "$(sed -n 's/^POSTGRES_USER=//p' .env)" -d "$(sed -n 's/^POSTGRES_DB=//p' .env)" -v ON_ERROR_STOP=1 > /dev/null

# Two accounts with notifications, their weights in kilograms: the bell's journey reads the first
# and marks its notifications read, and the phone's journey shows those of the second.
# Prints the account's address, password and access token.
notified_account() {
  local email password token missing profile
  email="notified-$(openssl rand -hex 4)@example.test"
  password="Notified-$(openssl rand -hex 12)"
  token=$(jq -n --arg email "$email" --arg password "$password" \
      '{email: $email, password: $password, displayName: "Notified"}' |
    curl -fsS -H 'Content-Type: application/json' --data @- "$api/auth/register" | jq -r .tokens.accessToken)
  curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -X PATCH --data '{"weightUnit":"kg"}' "$api/users/me" > /dev/null
  for profile in Ala:64 Ola:58; do
    missing=$(cat /proc/sys/kernel/random/uuid)
    jq -n --arg name "${profile%%:*}" --argjson kg "${profile##*:}" --arg missing "$missing" \
        '{name: $name, age: 30, sex: "female", heightCm: 168, weightKg: $kg, preferences: {favoriteIngredientIds: [$missing]}}' |
      curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' --data @- "$api/profiles" > /dev/null
  done
  echo "$email $password $token"
}
read -r notified_email notified_password notified_token <<< "$(notified_account)"
read -r phone_email phone_password phone_token <<< "$(notified_account)"
unread_of() { curl -fsS -H "Authorization: Bearer $1" "$api/notifications/unread" | jq length; }

# An account where it is two in the afternoon now (Etc/GMT-2 is two hours ahead of UTC), with Ala
# reminded to drink towards the 2 l a new profile aims at. Prints its address, password and token.
water_account() {
  local email password token ahead zone
  email="water-$(openssl rand -hex 4)@example.test"
  password="Water-$(openssl rand -hex 12)"
  ahead=$((14 - 10#$(date -u +%H)))
  if [ "$ahead" -gt 0 ]; then zone="Etc/GMT-$ahead"; elif [ "$ahead" -lt 0 ]; then zone="Etc/GMT+$((-ahead))"; else zone="Etc/GMT"; fi
  token=$(jq -n --arg email "$email" --arg password "$password" \
      '{email: $email, password: $password, displayName: "Water"}' |
    curl -fsS -H 'Content-Type: application/json' --data @- "$api/auth/register" | jq -r .tokens.accessToken)
  jq -n --arg zone "$zone" '{weightUnit: "kg", timeZone: $zone}' |
    curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -X PATCH --data @- "$api/users/me" > /dev/null
  jq -n '{name: "Ala", age: 30, sex: "female", heightCm: 168, weightKg: 64, waterReminders: true}' |
    curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' --data @- "$api/profiles" > /dev/null
  echo "$email $password $token"
}
read -r water_email water_password water_token <<< "$(water_account)"
reminded_to_drink() { curl -fsS -H "Authorization: Bearer $1" "$api/notifications/unread" | jq '[.[] | select(.type == "water_reminder")] | length'; }

# An account where it is nine in the evening now, on the day before where the zone would have to be
# further ahead than any is, with Ala and Ola reminded at six to write the day down. Prints its
# address, password and token.
diary_account() {
  local email password token ahead zone name
  email="diary-$(openssl rand -hex 4)@example.test"
  password="Diary-$(openssl rand -hex 12)"
  ahead=$((21 - 10#$(date -u +%H)))
  if [ "$ahead" -gt 14 ]; then ahead=$((ahead - 24)); fi
  if [ "$ahead" -gt 0 ]; then zone="Etc/GMT-$ahead"; elif [ "$ahead" -lt 0 ]; then zone="Etc/GMT+$((-ahead))"; else zone="Etc/GMT"; fi
  token=$(jq -n --arg email "$email" --arg password "$password" \
      '{email: $email, password: $password, displayName: "Diary"}' |
    curl -fsS -H 'Content-Type: application/json' --data @- "$api/auth/register" | jq -r .tokens.accessToken)
  jq -n --arg zone "$zone" '{weightUnit: "kg", timeZone: $zone}' |
    curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -X PATCH --data @- "$api/users/me" > /dev/null
  for name in Ala Ola; do
    jq -n --arg name "$name" '{name: $name, age: 30, sex: "female", heightCm: 168, weightKg: 64, diaryReminders: true, diaryReminderHour: 18}' |
      curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' --data @- "$api/profiles" > /dev/null
  done
  echo "$email $password $token"
}
read -r diary_email diary_password diary_token <<< "$(diary_account)"
read -r diary_phone_email diary_phone_password diary_phone_token <<< "$(diary_account)"
reminded_of_the_diary() { curl -fsS -H "Authorization: Bearer $1" "$api/notifications/unread" | jq '[.[] | select(.type == "diary_reminder")] | length'; }

compose up -d worker

# The admin API takes requests only from the application's own origin.
origin="Origin: $(sed -n 's/^APP_URL=//p' .env)"
jar=$(mktemp)
printf '{"user":"%s","password":"%s"}' "$(sed -n 's/^ADMIN_USER=//p' .env)" "$admin_password" |
  curl -fsS -c "$jar" -b "$jar" -H "$origin" -H 'Content-Type: application/json' --data @- "$api/admin/session"
curl -fsS -c "$jar" -b "$jar" -H "$origin" -X POST "$api/admin/db/update" > /dev/null
status=unknown
for _ in $(seq 1 300); do
  state=$(curl -fsS -c "$jar" -b "$jar" -H "$origin" "$api/admin/db/update/status")
  status=$(jq -r .status <<< "$state")
  [ "$status" = "done" ] && break
  if [ "$status" = error ]; then
    echo "::error::The catalogue update failed: $(jq -r .error <<< "$state")"
    exit 1
  fi
  sleep 1
done
if [ "$status" != "done" ]; then
  echo "::error::The catalogue update did not finish: $state"
  exit 1
fi
curl -fsS -c "$jar" -b "$jar" -H "$origin" -X DELETE "$api/admin/session" > /dev/null
rm -f "$jar"

# Two reminders from the worker's first pass and two reviews from the update, for each account,
# a reminder to drink for the third, and a reminder to write the day down for each profile of the fourth.
unread=0
phone_unread=0
water_unread=0
diary_unread=0
diary_phone_unread=0
for _ in $(seq 1 60); do
  unread=$(unread_of "$notified_token")
  phone_unread=$(unread_of "$phone_token")
  water_unread=$(reminded_to_drink "$water_token")
  diary_unread=$(reminded_of_the_diary "$diary_token")
  diary_phone_unread=$(reminded_of_the_diary "$diary_phone_token")
  [ "$unread" = 4 ] && [ "$phone_unread" = 4 ] && [ "$water_unread" = 1 ] && [ "$diary_unread" = 2 ] && [ "$diary_phone_unread" = 2 ] && break
  sleep 1
done
if [ "$unread" != 4 ] || [ "$phone_unread" != 4 ] || [ "$water_unread" != 1 ] || [ "$diary_unread" != 2 ] || [ "$diary_phone_unread" != 2 ]; then
  compose logs --no-color --tail 40 worker
  echo "::error::The accounts for the notifications have $unread and $phone_unread unread, not the 4 the tests read, $water_unread reminders to drink, not 1, and $diary_unread and $diary_phone_unread reminders to write the day down, not 2 each."
  exit 1
fi
arguments="-Pandroid.testInstrumentationRunnerArguments.notifiedEmail=$notified_email -Pandroid.testInstrumentationRunnerArguments.notifiedPassword=$notified_password"
arguments="$arguments -Pandroid.testInstrumentationRunnerArguments.phoneEmail=$phone_email -Pandroid.testInstrumentationRunnerArguments.phonePassword=$phone_password"
arguments="$arguments -Pandroid.testInstrumentationRunnerArguments.waterEmail=$water_email -Pandroid.testInstrumentationRunnerArguments.waterPassword=$water_password"
arguments="$arguments -Pandroid.testInstrumentationRunnerArguments.diaryEmail=$diary_email -Pandroid.testInstrumentationRunnerArguments.diaryPassword=$diary_password"
arguments="$arguments -Pandroid.testInstrumentationRunnerArguments.diaryPhoneEmail=$diary_phone_email -Pandroid.testInstrumentationRunnerArguments.diaryPhonePassword=$diary_phone_password"
if [ -n "${GITHUB_ENV:-}" ]; then
  echo "::add-mask::$notified_password"
  echo "::add-mask::$phone_password"
  echo "::add-mask::$water_password"
  echo "::add-mask::$diary_password"
  echo "::add-mask::$diary_phone_password"
  echo "NOTIFIED_ACCOUNT=$arguments" >> "$GITHUB_ENV"
else
  echo "Gradle arguments for the notifications' journey: $arguments"
fi

echo "diet-app $(curl -fsS "$api/config" | jq -r .instance.version) is up, with its catalogue loaded"
