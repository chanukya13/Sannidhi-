FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production PORT=3000
COPY --chown=node:node review-web/package.json review-web/server.js review-web/cloud.js review-web/native-integrations.js ./
COPY --chown=node:node review-web/dist ./dist
USER node
EXPOSE 3000
HEALTHCHECK --interval=10s --timeout=4s --start-period=3s CMD node -e "fetch('http://127.0.0.1:3000/api/health').then(r=>{if(!r.ok)process.exit(1)}).catch(()=>process.exit(1))"
CMD ["node","server.js"]
