#!/usr/bin/env bash
# =====================================================================================================
#  Deploie WellNest sur un cluster Kubernetes Linux (Killercoda, kubeadm, minikube...).
#
#    git clone https://github.com/Aziz-BEN-TEKAYA/WellNest.git && cd WellNest
#    bash k8s/deploy.sh            # deploie puis attend que tout soit pret (10 a 15 min la 1re fois)
#    bash k8s/deploy.sh --no-wait  # deploie sans attendre
#
#  Les images sont telechargees depuis Docker Hub (azizbentekaya/wellnest-*:1.0) : rien a construire.
#  Ensuite :  bash k8s/port-forward.sh   (Gateway, Keycloak, Eureka, front sur la machine)
#  Sous Windows avec k3s dans WSL : utiliser deploy.ps1.
# =====================================================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NS=wellnest
WAIT=true
[[ "${1:-}" == "--no-wait" ]] && WAIT=false

step() { printf '\n\033[1;32m==> %s\033[0m\n' "$*"; }

command -v kubectl >/dev/null || { echo "kubectl introuvable"; exit 1; }
kubectl get nodes >/dev/null || { echo "Pas de cluster joignable (kubectl get nodes)"; exit 1; }

step "Noeuds du cluster"
kubectl get nodes -o wide
# Sur Killercoda, le noeud controlplane refuse les pods par defaut : on l'ouvre pour avoir plus de memoire
kubectl taint nodes --all node-role.kubernetes.io/control-plane- >/dev/null 2>&1 || true

step "Stockage des volumes (PersistentVolumeClaim)"
if kubectl get storageclass -o jsonpath='{.items[*].metadata.annotations.storageclass\.kubernetes\.io/is-default-class}' 2>/dev/null | grep -q true; then
  kubectl get storageclass
else
  echo "Aucune StorageClass par defaut : installation de local-path-provisioner (Rancher)"
  kubectl apply -f https://raw.githubusercontent.com/rancher/local-path-provisioner/v0.0.31/deploy/local-path-storage.yaml
  kubectl patch storageclass local-path -p '{"metadata":{"annotations":{"storageclass.kubernetes.io/is-default-class":"true"}}}'
fi

step "Namespace et configuration Keycloak (realm + theme tires de infra/keycloak)"
kubectl apply -f "$ROOT/k8s/00-namespace.yaml"
KC="$ROOT/infra/keycloak"
THEME="$KC/themes/wellnest/login"
kubectl -n "$NS" create configmap keycloak-realm --from-file="$KC/realm-wellnest.json" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl -n "$NS" create configmap keycloak-theme \
  --from-file="$THEME/theme.properties" \
  --from-file="$THEME/messages/messages_fr.properties" \
  --from-file="$THEME/messages/messages_en.properties" \
  --from-file="$THEME/resources/css/wellnest.css" \
  --dry-run=client -o yaml | kubectl apply -f -

step "Manifestes (infra, Eureka, Gateway, microservices, front)"
kubectl apply -f "$ROOT/k8s/"

if ! $WAIT; then
  echo; echo "Suivre le demarrage :  kubectl -n $NS get pods -w"
  exit 0
fi

step "Attente des pods (telechargement des images puis demarrage)"
start=$(date +%s)
if kubectl -n "$NS" wait --for=condition=Available deployment --all --timeout=1200s; then
  echo "Tout est pret en $(( ($(date +%s) - start) / 60 )) min $(( ($(date +%s) - start) % 60 )) s"
else
  echo "Certains pods ne sont pas prets. Pour comprendre :"
  echo "  kubectl -n $NS get pods"
  echo "  kubectl -n $NS describe pod <nom>     (Pending = pas assez de memoire ; ImagePullBackOff = image)"
  echo "  kubectl -n $NS logs <nom>"
fi
kubectl -n "$NS" get pods -o wide

cat <<EOF

Commandes utiles pour la demo :
  kubectl -n $NS get pods,svc               # les pods et les services
  kubectl -n $NS get deploy                 # les deploiements (1 replica chacun)
  kubectl -n $NS scale deploy ms2 --replicas=2   # 2 instances de MS2 -> visibles dans Eureka
  kubectl -n $NS logs deploy/gateway        # logs de la Gateway
  bash k8s/port-forward.sh                  # ouvrir Gateway :8888, Keycloak :8180, Eureka :8761, front :4200
EOF
