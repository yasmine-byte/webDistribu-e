const { Eureka } = require('eureka-js-client');

/** Builds the Eureka client that registers this instance as MEETING. */
module.exports = function createEurekaClient(port) {
  const baseUrl = `http://localhost:${port}`;

  return new Eureka({
    instance: {
      app: 'MEETING',
      instanceId: `localhost:meeting:${port}`, // unique per instance
      hostName: 'localhost',
      ipAddr: '127.0.0.1',
      vipAddress: 'meeting',
      port: { $: port, '@enabled': true },
      homePageUrl: `${baseUrl}/`,
      statusPageUrl: `${baseUrl}/info`, // link shown in the Eureka dashboard
      healthCheckUrl: `${baseUrl}/health`,
      dataCenterInfo: {
        '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
        name: 'MyOwn',
      },
    },
    eureka: {
      host: 'localhost',
      port: 8761,
      servicePath: '/eureka/apps/',
    },
  });
};
