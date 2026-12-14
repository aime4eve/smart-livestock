FROM nginx:alpine

# Redirect target port for the direct-intranet http entry (#81 follow-up).
# Differs per environment (test 18443 / dev 19443); injected at build time
# from docker-compose build.args. Without it the 308 pointed at a dead 443.
ARG REDIRECT_HTTPS_PORT=18443

COPY infrastructure/nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY infrastructure/nginx/serving.inc /etc/nginx/conf.d/serving.inc
RUN sed -i "s/__REDIRECT_HTTPS_PORT__/${REDIRECT_HTTPS_PORT}/" /etc/nginx/conf.d/default.conf
COPY infrastructure/nginx/empty.png /usr/share/nginx/html/empty.png
COPY frontend /usr/share/nginx/html
RUN chmod -R a+rX /usr/share/nginx/html
