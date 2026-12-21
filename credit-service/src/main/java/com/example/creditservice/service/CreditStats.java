package com.example.creditservice.service;

import com.example.creditservice.domain.Channel;

import java.util.Map;

/**
 * Indicateurs du tableau de bord conseiller.
 *
 * @param averageDecisionHours délai moyen entre dépôt et décision (demandes traitées), null s'il n'y en a aucune
 */
public record CreditStats(long pending, long accepted, long refused, long total,
                          Double averageDecisionHours, Map<Channel, Long> byChannel) {
}
