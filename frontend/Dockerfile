# 화면(Vue) 이미지: 1단계에서 정적 파일(HTML·JS·CSS)로 빌드하고, 2단계에서 Nginx가 그 파일을 전달 (LexiVault와 같은 구조)

# ===== 1단계: 빌드 =====
FROM node:22-slim AS build
WORKDIR /app
# 의존성 목록만 먼저 복사해서 설치 (package*.json이 안 바뀌면 다음 빌드에서 캐시 사용)
COPY package.json package-lock.json ./
# package-lock.json에 적힌 버전 그대로 설치
RUN npm ci
# 소스 복사 후 배포용 빌드 → /app/dist (API 주소는 코드에 '/api'로 고정되어 있어 따로 넘길 값 없음)
COPY . .
# 데모 서버면 로그인 화면에 체험용 계정 버튼을 보여 줌 (빌드할 때 코드에 들어감, docker-compose.yml에서 넘김)
ARG VITE_DEMO=false
ENV VITE_DEMO=${VITE_DEMO}
RUN npm run build

# ===== 2단계: 실행 (Nginx) =====
FROM nginx:1.27-alpine
# 정적 파일 전달 + /api 요청을 백엔드로 넘기는 설정
COPY nginx.conf /etc/nginx/conf.d/default.conf
# 1단계에서 만든 정적 파일만 복사
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
