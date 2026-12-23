// Smart EV Charging Network on Azure Container Apps (Consumption plan, every app scales to zero).
// Deployed by deploy/azure/deploy.sh, which reads deploy/azure/azure.env (see docs/DEPLOYMENT_AZURE.md).
//
//   Browser --HTTPS--> frontend (external ingress, nginx: static React app + /api/** routing)
//                        |-- http://station-service       (internal ingress)
//                        |-- http://reservation-service   (internal ingress)
//                        |-- http://charging-service      (internal ingress)
//                        '-- http://billing-service       (internal ingress)
//   PostgreSQL: Neon (one project per service). RabbitMQ: CloudAMQP (AMQPS). Images: GHCR.

@description('Azure region for the Container Apps environment.')
param location string = resourceGroup().location

@description('Name of the Container Apps environment.')
param environmentName string = 'ev-charging-env'

@description('Image prefix, e.g. ghcr.io/alaraatesci')
param imageRegistry string

@description('Image tag: latest or a commit SHA published by publish-images.yml.')
param imageTag string = 'latest'

@description('GHCR user for private packages; empty when the packages are public.')
param ghcrUsername string = ''

@secure()
@description('GHCR token (read:packages) for private packages; empty when the packages are public.')
param ghcrToken string = ''

@secure()
@minLength(32)
param jwtSecret string

param stationDbUrl string
param stationDbUser string
@secure()
param stationDbPassword string

param reservationDbUrl string
param reservationDbUser string
@secure()
param reservationDbPassword string

param chargingDbUrl string
param chargingDbUser string
@secure()
param chargingDbPassword string

param billingDbUrl string
param billingDbUser string
@secure()
param billingDbPassword string

@secure()
@description('CloudAMQP AMQPS URL: amqps://user:password@host/vhost')
param rabbitmqUrl string

@secure()
@description('The password part of rabbitmqUrl (the services require RABBITMQ_PASSWORD to be set).')
param rabbitmqPassword string

param chargingSimulationPowerKw string = '22'

// Free-grant friendly sizes: one replica at most, zero when idle.
var javaResources = {
  cpu: json('0.5')
  memory: '1Gi'
}
var frontendResources = {
  cpu: json('0.25')
  memory: '0.5Gi'
}
var httpRule = {
  name: 'http-requests'
  http: {
    metadata: {
      concurrentRequests: '20'
    }
  }
}
var usePrivateRegistry = !empty(ghcrUsername)
var registries = usePrivateRegistry ? [
  {
    server: 'ghcr.io'
    username: ghcrUsername
    passwordSecretRef: 'ghcr-token'
  }
] : []
var registrySecrets = usePrivateRegistry ? [
  {
    name: 'ghcr-token'
    value: ghcrToken
  }
] : []

// No appLogsConfiguration: no Log Analytics workspace, which is not covered by the free grant.
resource environment 'Microsoft.App/managedEnvironments@2024-03-01' = {
  name: environmentName
  location: location
  properties: {}
}

resource station 'Microsoft.App/containerApps@2024-03-01' = {
  name: 'station-service'
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      ingress: {
        external: false
        targetPort: 8080
        transport: 'auto'
      }
      registries: registries
      secrets: concat(registrySecrets, [
        {
          name: 'db-password'
          value: stationDbPassword
        }
      ])
    }
    template: {
      containers: [
        {
          name: 'station-service'
          image: '${imageRegistry}/ev-station-service:${imageTag}'
          resources: javaResources
          env: [
            { name: 'SERVER_PORT', value: '8080' }
            { name: 'STATION_DB_URL', value: stationDbUrl }
            { name: 'STATION_DB_USER', value: stationDbUser }
            { name: 'STATION_DB_PASSWORD', secretRef: 'db-password' }
          ]
        }
      ]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [ httpRule ]
      }
    }
  }
}

resource reservation 'Microsoft.App/containerApps@2024-03-01' = {
  name: 'reservation-service'
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      ingress: {
        external: false
        targetPort: 8082
        transport: 'auto'
      }
      registries: registries
      secrets: concat(registrySecrets, [
        {
          name: 'db-password'
          value: reservationDbPassword
        }
        {
          name: 'jwt-secret'
          value: jwtSecret
        }
        {
          name: 'rabbitmq-url'
          value: rabbitmqUrl
        }
        {
          name: 'rabbitmq-password'
          value: rabbitmqPassword
        }
      ])
    }
    template: {
      containers: [
        {
          name: 'reservation-service'
          image: '${imageRegistry}/ev-reservation-service:${imageTag}'
          resources: javaResources
          env: [
            { name: 'SERVER_PORT', value: '8082' }
            { name: 'RESERVATION_DB_URL', value: reservationDbUrl }
            { name: 'RESERVATION_DB_USER', value: reservationDbUser }
            { name: 'RESERVATION_DB_PASSWORD', secretRef: 'db-password' }
            { name: 'STATION_SERVICE_URL', value: 'http://${station.name}' }
            // Literal name: Charging already refers to this app, so charging.name would be a circular reference.
            { name: 'CHARGING_SERVICE_URL', value: 'http://charging-service' }
            { name: 'SPRING_RABBITMQ_ADDRESSES', secretRef: 'rabbitmq-url' }
            { name: 'RABBITMQ_PASSWORD', secretRef: 'rabbitmq-password' }
            { name: 'JWT_SECRET', secretRef: 'jwt-secret' }
          ]
        }
      ]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [
          httpRule
          // Wakes Reservation from zero when a ChargingSessionCompleted event waits in its queue,
          // so the reservation is completed and its charging point is free again.
          {
            name: 'charging-events-queue'
            custom: {
              type: 'rabbitmq'
              metadata: {
                queueName: 'reservation.charging-session-completed'
                mode: 'QueueLength'
                value: '1'
              }
              auth: [
                {
                  secretRef: 'rabbitmq-url'
                  triggerParameter: 'host'
                }
              ]
            }
          }
        ]
      }
    }
  }
}

resource charging 'Microsoft.App/containerApps@2024-03-01' = {
  name: 'charging-service'
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      ingress: {
        external: false
        targetPort: 8083
        transport: 'auto'
      }
      registries: registries
      secrets: concat(registrySecrets, [
        {
          name: 'db-password'
          value: chargingDbPassword
        }
        {
          name: 'jwt-secret'
          value: jwtSecret
        }
        {
          name: 'rabbitmq-url'
          value: rabbitmqUrl
        }
        {
          name: 'rabbitmq-password'
          value: rabbitmqPassword
        }
      ])
    }
    template: {
      containers: [
        {
          name: 'charging-service'
          image: '${imageRegistry}/ev-charging-service:${imageTag}'
          resources: javaResources
          env: [
            { name: 'CHARGING_SERVICE_PORT', value: '8083' }
            { name: 'CHARGING_DB_URL', value: chargingDbUrl }
            { name: 'CHARGING_DB_USERNAME', value: chargingDbUser }
            { name: 'CHARGING_DB_PASSWORD', secretRef: 'db-password' }
            // Spring Boot: spring.rabbitmq.addresses overrides host, port, user and vhost; amqps enables TLS.
            { name: 'SPRING_RABBITMQ_ADDRESSES', secretRef: 'rabbitmq-url' }
            { name: 'RABBITMQ_PASSWORD', secretRef: 'rabbitmq-password' }
            { name: 'JWT_SECRET', secretRef: 'jwt-secret' }
            { name: 'RESERVATION_SERVICE_URL', value: 'http://${reservation.name}' }
            // Student 2's service marks a booked, not cancelled reservation as ACTIVE.
            { name: 'RESERVATION_APPROVED_STATUSES', value: 'ACTIVE' }
            { name: 'CHARGING_SIMULATION_POWER_KW', value: chargingSimulationPowerKw }
          ]
        }
      ]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [ httpRule ]
      }
    }
  }
}

resource billing 'Microsoft.App/containerApps@2024-03-01' = {
  name: 'billing-service'
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      ingress: {
        external: false
        targetPort: 8084
        transport: 'auto'
      }
      registries: registries
      secrets: concat(registrySecrets, [
        {
          name: 'db-password'
          value: billingDbPassword
        }
        {
          name: 'jwt-secret'
          value: jwtSecret
        }
        {
          name: 'rabbitmq-url'
          value: rabbitmqUrl
        }
        {
          name: 'rabbitmq-password'
          value: rabbitmqPassword
        }
      ])
    }
    template: {
      containers: [
        {
          name: 'billing-service'
          image: '${imageRegistry}/ev-billing-service:${imageTag}'
          resources: javaResources
          env: [
            { name: 'BILLING_SERVICE_PORT', value: '8084' }
            { name: 'BILLING_DB_URL', value: billingDbUrl }
            { name: 'BILLING_DB_USERNAME', value: billingDbUser }
            { name: 'BILLING_DB_PASSWORD', secretRef: 'db-password' }
            { name: 'SPRING_RABBITMQ_ADDRESSES', secretRef: 'rabbitmq-url' }
            { name: 'RABBITMQ_PASSWORD', secretRef: 'rabbitmq-password' }
            { name: 'JWT_SECRET', secretRef: 'jwt-secret' }
          ]
        }
      ]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [
          httpRule
          // Wakes Billing from zero when a ChargingSessionCompleted event waits in its queue,
          // so invoices are created even if nobody opens the billing page.
          {
            name: 'charging-events-queue'
            custom: {
              type: 'rabbitmq'
              metadata: {
                queueName: 'billing.charging-session-completed'
                mode: 'QueueLength'
                value: '1'
              }
              auth: [
                {
                  secretRef: 'rabbitmq-url'
                  triggerParameter: 'host'
                }
              ]
            }
          }
        ]
      }
    }
  }
}

resource frontend 'Microsoft.App/containerApps@2024-03-01' = {
  name: 'frontend'
  location: location
  properties: {
    managedEnvironmentId: environment.id
    configuration: {
      ingress: {
        external: true
        targetPort: 80
        transport: 'auto'
        allowInsecure: false
      }
      registries: registries
      secrets: registrySecrets
    }
    template: {
      containers: [
        {
          name: 'frontend'
          image: '${imageRegistry}/ev-frontend:${imageTag}'
          resources: frontendResources
          env: [
            { name: 'STATION_UPSTREAM', value: 'http://${station.name}' }
            { name: 'RESERVATION_UPSTREAM', value: 'http://${reservation.name}' }
            { name: 'CHARGING_UPSTREAM', value: 'http://${charging.name}' }
            { name: 'BILLING_UPSTREAM', value: 'http://${billing.name}' }
            // Use the environment's DNS server from /etc/resolv.conf (frontend/nginx/15-resolver.envsh).
            { name: 'NGINX_RESOLVER', value: 'auto' }
          ]
        }
      ]
      scale: {
        minReplicas: 0
        maxReplicas: 1
        rules: [ httpRule ]
      }
    }
  }
}

output frontendUrl string = 'https://${frontend.properties.configuration.ingress.fqdn}'
