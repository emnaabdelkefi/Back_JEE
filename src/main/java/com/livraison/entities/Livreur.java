package com.livraison.entities;

import jakarta.persistence.*;

@Entity
public class Livreur extends Utilisateur {

    private String telephone;
    private String vehicule;
    private String gouvernorat;

    public Livreur() {}

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getVehicule() { return vehicule; }
    public void setVehicule(String vehicule) { this.vehicule = vehicule; }

    public String getGouvernorat() { return gouvernorat; }
    public void setGouvernorat(String gouvernorat) { this.gouvernorat = gouvernorat; }
}