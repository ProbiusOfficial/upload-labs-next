FROM nginx:alpine

COPY levels/14-cdn-origin/docker/nginx/entrypoint.sh /usr/local/bin/lab-cdn-entrypoint
RUN chmod 755 /usr/local/bin/lab-cdn-entrypoint

ENTRYPOINT ["/usr/local/bin/lab-cdn-entrypoint"]
CMD ["nginx", "-g", "daemon off;"]
