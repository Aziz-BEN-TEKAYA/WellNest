# Image Docker du front Angular, utilisee par docker-compose.yml a la racine du depot
# Etape 1 : build de production (memes commandes que la CI)
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts
COPY . .
RUN npm run build

# Etape 2 : nginx sert les fichiers compiles et relaie /api vers l'API Gateway
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/wellnest-ui/browser /usr/share/nginx/html
EXPOSE 80
