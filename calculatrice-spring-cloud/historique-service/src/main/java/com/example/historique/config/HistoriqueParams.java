package com.example.historique.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Regroupe les proprietes historique.* du depot de configuration :
// historique.max-operations -> maxOperations (tirets -> camelCase)
// historique.message        -> message
// Spring remplit les attributs par les setters, et les re-remplit
// apres un refresh : aucun @RefreshScope necessaire.
@ConfigurationProperties(prefix = "historique")
public class HistoriqueParams {

    private int maxOperations;
    private String message;

    public int getMaxOperations() { return maxOperations; }
    public void setMaxOperations(int maxOperations) { this.maxOperations = maxOperations; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    @Override
    public String toString() {
        return "HistoriqueParams{maxOperations=" + maxOperations + ", message='" + message + "'}";
    }
}
