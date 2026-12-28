package com.example.statementservice.batch;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/** Lecture des opérations dans l'ebank-service : instance trouvée via Eureka, puis appel REST direct. */
@Component
public class EbankOperationsClient {

    private final LoadBalancerClient loadBalancer;
    private final String serviceId;
    private final RestClient restClient = RestClient.create();

    public EbankOperationsClient(LoadBalancerClient loadBalancer,
                                 @Value("${ebank.statements.ebank-service-id:ebank-service}") String serviceId) {
        this.loadBalancer = loadBalancer;
        this.serviceId = serviceId;
    }

    public List<MonthlyAccountOperations> monthlyOperations(String month) {
        ServiceInstance instance = loadBalancer.choose(serviceId);
        if (instance == null) {
            throw new IllegalStateException("Aucune instance de " + serviceId + " enregistrée dans Eureka");
        }
        List<MonthlyAccountOperations> body = restClient.get()
                .uri(instance.getUri() + "/operations/monthly?month={month}", month)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return body != null ? body : List.of();
    }
}
