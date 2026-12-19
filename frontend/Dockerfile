# 1단계: Vue 빌드. 결과는 정적 파일이라 빌드하는 컴퓨터의 CPU로 돌린다.
FROM --platform=$BUILDPLATFORM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

# 2단계: nginx가 화면을 내보내고 /api 요청을 백엔드로 넘긴다.
FROM nginx:1.30-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html
EXPOSE 80
