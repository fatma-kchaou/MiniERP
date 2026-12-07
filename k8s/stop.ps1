# Met MiniERP Cloud en pause sur Kubernetes : 0 pod, mais les donnees (volumes) et la configuration sont gardees.
# Relancer ensuite : powershell -ExecutionPolicy Bypass -File k8s\deploy.ps1
# Tout supprimer, Y COMPRIS les donnees de la base : kubectl delete namespace minierp
kubectl -n minierp scale deployment --all --replicas=0
kubectl -n minierp scale statefulset --all --replicas=0
kubectl -n minierp get pods
Write-Host "MiniERP est en pause sur Kubernetes (donnees conservees)." -ForegroundColor Green
