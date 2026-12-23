const app = require('./app');
const createEurekaClient = require('./config/eureka');

// Change the port to run several instances: PORT=8093 npm start
const PORT = Number(process.env.PORT) || 8083;

const eurekaClient = createEurekaClient(PORT);

const server = app.listen(PORT, (err) => {
  if (err) {
    console.error(`Cannot start on port ${PORT}: ${err.message}`);
    process.exit(1);
  }
  console.log(`meeting microservice running on http://localhost:${PORT}`);
  console.log(`Swagger UI: http://localhost:${PORT}/swagger-ui`);
  eurekaClient.start((error) => {
    if (error) console.error(`Eureka registration failed: ${error.message}`);
  });
});

// Leave the registry immediately instead of waiting for the lease to expire
function shutdown() {
  eurekaClient.stop(() => server.close(() => process.exit(0)));
  setTimeout(() => process.exit(0), 3000).unref();
}
process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
