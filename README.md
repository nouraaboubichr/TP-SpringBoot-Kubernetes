# TP — Spring Boot sur Kubernetes (Minikube)

Application Java 17 / Maven / Spring Boot 3.3.0 : API REST, conteneur Docker,
déploiement Kubernetes à deux réplicas, Service NodePort et variante ConfigMap.

## Structure
```text
TP-SpringBoot-Kubernetes/
├── pom.xml
├── Dockerfile
├── k8s-namespace.yaml
├── k8s-deployment.yaml
├── k8s-service.yaml
├── k8s-configmap.yaml
├── k8s-deployment-configmap.yaml
└── src/
    ├── main/java/com/example/demok8s/
    │   ├── DemoK8sApplication.java
    │   └── api/HelloController.java
    ├── main/resources/application.properties
    └── test/java/com/example/demok8s/api/HelloControllerTest.java
```

## 1. Prérequis

JDK 17 ou supérieur compatible, Maven, Docker Desktop/Engine démarré,
Minikube et kubectl installés.

```bash
java -version
mvn -version
docker --version
minikube version
kubectl version --client
```

Toutes les commandes sont à exécuter depuis le dossier décompressé.
Sous Windows PowerShell, utiliser `curl.exe` ou `Invoke-RestMethod` à la place
de `curl` si celui-ci est un alias.

## 2. Compiler et tester en local

```bash
mvn clean verify
mvn spring-boot:run
```

Dans un autre terminal :

```bash
curl http://localhost:8080/api/hello
curl http://localhost:8080/actuator/health
```

Réponse attendue sans variable APP_MESSAGE :

```json
{"message":"Hello from Spring Boot on Kubernetes","status":"OK"}
```

L'Actuator expose `/actuator/health`, utilisé par la sonde Kubernetes.
Arrêter le serveur local avec Ctrl+C avant de poursuivre.

## 3. Construire l'image Docker

Le Dockerfile recrée le conteneur à partir du JAR compilé. Le POM utilise
le parent Spring Boot pour fournir les versions des dépendances et le plugin de
packaging. Le runtime est Java 17 JRE Alpine (pas besoin du compilateur Java
dans l'image finale).

```bash
mvn clean package -DskipTests
docker build -t demo-k8s:1.0.0 .
docker image ls demo-k8s
```

Test facultatif :

```bash
docker run --rm -p 127.0.0.1:8080:8080 demo-k8s:1.0.0
```

Tester `http://localhost:8080/api/hello`, puis arrêter le conteneur.

## 4. Démarrer Minikube et charger l'image

```bash
minikube start --driver=docker
kubectl config use-context minikube
kubectl get nodes
minikube image load demo-k8s:1.0.0
minikube image ls
```

Cette méthode fonctionne indépendamment du shell. Elle charge l'image locale
dans Minikube sans la publier sur Docker Hub.

Autre méthode, comme dans le sujet, avec le driver Docker :

Bash :
```bash
eval "$(minikube docker-env)"
docker build -t demo-k8s:1.0.0 .
```

PowerShell :
```powershell
minikube -p minikube docker-env --shell powershell | Invoke-Expression
docker build -t demo-k8s:1.0.0 .
```

Choisir **une** des deux méthodes. Après utilisation de docker-env, revenir
à l'environnement Docker habituel avec `minikube docker-env --unset`
et évaluer les commandes affichées dans le shell.

## 5. Créer le namespace et déployer l'application

```bash
kubectl apply -f k8s-namespace.yaml
kubectl get namespaces
kubectl apply -f k8s-deployment.yaml
kubectl rollout status deployment/demo-k8s-deployment -n lab-k8s --timeout=240s
kubectl get deployments -n lab-k8s
kubectl get pods -n lab-k8s -o wide
kubectl describe deployment demo-k8s-deployment -n lab-k8s
```

Attendu : deux pods `Running`, chacun `READY 1/1`, et un Deployment `2/2`.
Le Deployment injecte APP_MESSAGE et définit des sondes de démarrage,
de disponibilité et de vie. La startupProbe laisse le temps à Spring Boot
de démarrer avant les autres vérifications.

## 6. Exposer le Service NodePort

```bash
kubectl apply -f k8s-service.yaml
kubectl get svc -n lab-k8s
kubectl get endpointslices -n lab-k8s -l kubernetes.io/service-name=demo-k8s-service
minikube ip
```

Utiliser l'IP réellement retournée par Minikube, pas nécessairement celle du sujet :

```bash
curl http://IP_MINIKUBE:30080/api/hello
```

Avec Docker Desktop, particulièrement sous Windows, le NodePort peut ne pas être
directement accessible. Dans ce cas :

```bash
minikube service demo-k8s-service -n lab-k8s --url
```

Garder ce terminal ouvert si Minikube crée un tunnel ; dans un autre terminal,
appeler l'URL affichée suivie de `/api/hello`.

Autre possibilité (port-forward en local) :

```bash
kubectl port-forward -n lab-k8s svc/demo-k8s-service 8080:8080
```

Dans un autre terminal : `curl http://localhost:8080/api/hello`.

Réponse attendue avec le Deployment principal :

```json
{"message":"Hello from Kubernetes Deployment","status":"OK"}
```

Le message diffère du test local car le Deployment initialise APP_MESSAGE.

## 7. Observer les pods et tester la résilience

```bash
kubectl get pods -n lab-k8s -w
```

Dans un autre terminal, afficher les journaux :

```bash
kubectl logs -n lab-k8s -l app=demo-k8s --tail=30 --prefix=true
kubectl get pods -n lab-k8s
```

Sur un cluster de TP uniquement, supprimer un pod en remplaçant NOM_DU_POD
par son nom réel :

```bash
kubectl delete pod NOM_DU_POD -n lab-k8s
kubectl get pods -n lab-k8s -w
```

Le Deployment crée automatiquement un pod de remplacement pour retrouver
deux réplicas. Ctrl+C arrête l'observation.

## 8. Variante ConfigMap

Le code Java utilise déjà APP_MESSAGE : aucun rebuild de l'image n'est nécessaire.
Le fichier optionnel k8s-deployment-configmap.yaml représente le même Deployment
mais lit le message dans la ConfigMap.

```bash
kubectl apply -f k8s-configmap.yaml
kubectl apply -f k8s-deployment-configmap.yaml
kubectl rollout status deployment/demo-k8s-deployment -n lab-k8s --timeout=240s
kubectl get configmap -n lab-k8s
kubectl get pods -n lab-k8s
```

Tester à nouveau le endpoint `/api/hello` par NodePort ou port-forward.

```json
{"message":"Hello from ConfigMap in Kubernetes","status":"OK"}
```

Si la ConfigMap est modifiée ensuite, les variables d'environnement des pods
existants ne changent pas automatiquement. Relancer le Deployment pour
charger la nouvelle valeur :

```bash
kubectl apply -f k8s-configmap.yaml
kubectl rollout restart deployment/demo-k8s-deployment -n lab-k8s
kubectl rollout status deployment/demo-k8s-deployment -n lab-k8s
```

Pour revenir à la version de base : `kubectl apply -f k8s-deployment.yaml`.

## 9. Dépannage

- **ImagePullBackOff** : vérifier l'image et sa version, charger l'image avec minikube image load.
- **CrashLoopBackOff** : consulter kubectl logs et kubectl describe pod ; vérifier Java, port 8080 et Actuator.
- **Pods 0/1 Ready** : attendre le démarrage et vérifier /api/hello.
- **Service inaccessible** : vérifier selector app: demo-k8s, endpoints, port et tunnel Minikube sur Windows.
- **ConfigMap non trouvée** : appliquer k8s-configmap.yaml avant son Deployment.
- **Port 8080 occupé** : arrêter l'application locale, ou utiliser un autre port hôte pour port-forward.

## 10. Nettoyage

Supprimer uniquement les ressources de ce TP :

```bash
kubectl delete -f k8s-service.yaml --ignore-not-found
kubectl delete -f k8s-deployment.yaml --ignore-not-found
kubectl delete -f k8s-configmap.yaml --ignore-not-found
kubectl delete -f k8s-namespace.yaml --ignore-not-found
minikube stop
```

**Attention :** ne pas supprimer le namespace s'il contient d'autres ressources utiles.
