#!/usr/bin/env bash
# =====================================================================================================
#  Ouvre les adresses de WellNest sur la machine du cluster (Killercoda...) :
#    http://localhost:8888   API Gateway (Swagger : /swagger-ui.html)
#    http://localhost:8180   Keycloak (les jetons sont emis pour cette adresse)
#    http://localhost:8761   Eureka
#    http://localhost:4200   front
#
#  bash k8s/port-forward.sh        relais en arriere-plan (le terminal reste utilisable)
#  bash k8s/port-forward.sh stop   ferme les relais
#
#  Sur Killercoda, le menu "Traffic / Ports" ouvre ces ports dans le navigateur (relais sur 0.0.0.0).
#  Attention : la connexion au front passe par Keycloak sur localhost:8180 ; via l'adresse Killercoda,
#  le front s'affiche mais la connexion echoue. Pour la demo : kubectl, Eureka, Swagger et curl.
# =====================================================================================================
set -uo pipefail
NS=wellnest
PIDS=/tmp/wellnest-port-forward.pids

if [[ "${1:-}" == "stop" ]]; then
  [[ -f $PIDS ]] && xargs -r kill < "$PIDS" 2>/dev/null
  pkill -f "kubectl -n $NS port-forward" 2>/dev/null
  rm -f "$PIDS"; echo "Relais fermes."; exit 0
fi

: > "$PIDS"
for f in gateway:8888:8888 keycloak:8180:8180 eureka-server:8761:8761 frontend:4200:80; do
  IFS=: read -r svc local remote <<< "$f"
  # boucle : si le pod redemarre, le relais se reconnecte tout seul
  ( while true; do
      kubectl -n "$NS" port-forward "svc/$svc" "$local:$remote" --address 0.0.0.0 >/dev/null 2>&1
      sleep 2
    done ) &
  echo $! >> "$PIDS"
done
sleep 3
echo "Relais ouverts : Gateway :8888 | Keycloak :8180 | Eureka :8761 | front :4200"
echo "Test rapide :    curl -s localhost:8888/actuator/health"
echo "Fermer :         bash k8s/port-forward.sh stop"
