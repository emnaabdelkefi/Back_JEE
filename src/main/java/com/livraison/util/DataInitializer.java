package com.livraison.util;

import com.livraison.entities.Livreur;
import com.livraison.entities.Utilisateur;
import jakarta.persistence.EntityManager;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

@WebListener
public class DataInitializer implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            Long count = em.createQuery("SELECT COUNT(u) FROM Utilisateur u", Long.class)
                    .getSingleResult();

            if (count == 0) {

                // ADMIN
                Utilisateur admin = new Utilisateur();
                admin.setNom("Administrateur");
                admin.setEmail("admin@livraison.com");
                admin.setMotDePasse("admin123");
                admin.setRole("ADMIN");
                em.persist(admin);

                // LIVREURS
                String[][] livreurs = {
                        {"Ahmed Ben Ali",    "ahmed@livraison.com",   "livreur123", "Tunis"},
                        {"Mohamed Trabelsi", "mohamed@livraison.com", "livreur123", "Sfax"},
                        {"Karim Bouazizi",   "karim@livraison.com",   "livreur123", "Sousse"},
                        {"Yassine Gharbi",   "yassine@livraison.com", "livreur123", "Nabeul"},
                };
                for (String[] l : livreurs) {
                    Livreur livreur = new Livreur();
                    livreur.setNom(l[0]);
                    livreur.setEmail(l[1]);
                    livreur.setMotDePasse(l[2]);
                    livreur.setRole("LIVREUR");
                    livreur.setGouvernorat(l[3]);
                    em.persist(livreur);
                }

                // EXPEDITEURS - simple Utilisateur avec role EXPEDITEUR
                String[][] expediteurs = {
                        {"Société Ben Salah", "exp1@livraison.com", "exp123"},
                        {"Boutique Tunis",    "exp2@livraison.com", "exp123"},
                        {"Shop Online TN",    "exp3@livraison.com", "exp123"},
                };
                for (String[] e : expediteurs) {
                    Utilisateur exp = new Utilisateur();
                    exp.setNom(e[0]);
                    exp.setEmail(e[1]);
                    exp.setMotDePasse(e[2]);
                    exp.setRole("EXPEDITEUR");
                    em.persist(exp);
                }

                System.out.println("✅ Données initialisées avec succès !");
            }

            em.getTransaction().commit();
        } catch (Exception e) {
            em.getTransaction().rollback();
            e.printStackTrace();
        } finally {
            em.close();
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        JPAUtil.close();
    }
}