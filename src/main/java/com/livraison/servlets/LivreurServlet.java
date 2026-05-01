package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.livraison.entities.Livreur;
import com.livraison.util.JPAUtil;
import jakarta.persistence.EntityManager;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet("/livreurs/*")
public class LivreurServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    // ===== GET =====
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        EntityManager em = JPAUtil.getEntityManager();

        try {
            // GET /livreurs/stats — performance par livreur
            if ("/stats".equals(path)) {
                handleStats(res, em);
                return;
            }

            // GET /livreurs/{id}
            if (path != null && path.length() > 1) {
                Long id = Long.parseLong(path.substring(1));
                Livreur livreur = em.find(Livreur.class, id);
                if (livreur == null) {
                    res.setStatus(404);
                    return;
                }
                mapper.writeValue(res.getWriter(), livreur);
                return;
            }

            // GET /livreurs
            List<Livreur> liste = em.createQuery(
                    "SELECT l FROM Livreur l", Livreur.class).getResultList();
            mapper.writeValue(res.getWriter(), liste);

        } finally {
            em.close();
        }
    }

    private void handleStats(HttpServletResponse res, EntityManager em)
            throws IOException {

        List<Livreur> livreurs = em.createQuery(
                "SELECT l FROM Livreur l", Livreur.class).getResultList();

        List<Map<String, Object>> stats = new java.util.ArrayList<>();

        for (Livreur l : livreurs) {
            Map<String, Object> stat = new java.util.HashMap<>();
            stat.put("id", l.getId());
            stat.put("nom", l.getNom());
            stat.put("gouvernorat", l.getGouvernorat());

            Long totalAssignes = em.createQuery(
                    "SELECT COUNT(lv) FROM Livraison lv WHERE lv.livreur.id = :id",
                    Long.class).setParameter("id", l.getId()).getSingleResult();

            Long totalLivres = em.createQuery(
                    "SELECT COUNT(lv) FROM Livraison lv WHERE lv.livreur.id = :id " +
                            "AND lv.colis.statut = 'LIVRE'",
                    Long.class).setParameter("id", l.getId()).getSingleResult();

            Long totalEnCours = em.createQuery(
                    "SELECT COUNT(lv) FROM Livraison lv WHERE lv.livreur.id = :id " +
                            "AND lv.colis.statut = 'EN_COURS'",
                    Long.class).setParameter("id", l.getId()).getSingleResult();

            Long totalRetours = em.createQuery(
                    "SELECT COUNT(lv) FROM Livraison lv WHERE lv.livreur.id = :id " +
                            "AND lv.colis.statut = 'RETOUR'",
                    Long.class).setParameter("id", l.getId()).getSingleResult();

            Double totalPrix = em.createQuery(
                    "SELECT COALESCE(SUM(lv.colis.prix), 0.0) FROM Livraison lv " +
                            "WHERE lv.livreur.id = :id AND lv.colis.statut = 'LIVRE'",
                    Double.class).setParameter("id", l.getId()).getSingleResult();

            stat.put("totalAssignes", totalAssignes);
            stat.put("totalLivres", totalLivres);
            stat.put("totalEnCours", totalEnCours);
            stat.put("totalRetours", totalRetours);
            stat.put("totalPrix", totalPrix);

            stats.add(stat);
        }

        mapper.writeValue(res.getWriter(), stats);
    }

    // ===== POST =====
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        EntityManager em = JPAUtil.getEntityManager();

        try {
            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            Livreur livreur = new Livreur();
            livreur.setNom((String) body.get("nom"));
            livreur.setEmail((String) body.get("email"));
            livreur.setMotDePasse((String) body.get("motDePasse"));
            livreur.setRole("LIVREUR");
            livreur.setTelephone((String) body.get("telephone"));
            livreur.setVehicule((String) body.get("vehicule"));
            livreur.setGouvernorat((String) body.get("gouvernorat"));

            em.getTransaction().begin();
            em.persist(livreur);
            em.getTransaction().commit();

            res.setStatus(201);
            mapper.writeValue(res.getWriter(), livreur);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
            mapper.writeValue(res.getWriter(), Map.of("error", e.getMessage()));
        } finally {
            em.close();
        }
    }

    // ===== PUT =====
    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        Long id = Long.parseLong(path.substring(1));

        EntityManager em = JPAUtil.getEntityManager();
        try {
            Livreur livreur = em.find(Livreur.class, id);
            if (livreur == null) {
                res.setStatus(404);
                return;
            }

            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            if (body.containsKey("nom")) livreur.setNom((String) body.get("nom"));
            if (body.containsKey("email")) livreur.setEmail((String) body.get("email"));
            if (body.containsKey("telephone")) livreur.setTelephone((String) body.get("telephone"));
            if (body.containsKey("vehicule")) livreur.setVehicule((String) body.get("vehicule"));
            if (body.containsKey("gouvernorat")) livreur.setGouvernorat((String) body.get("gouvernorat"));
            if (body.containsKey("motDePasse")) livreur.setMotDePasse((String) body.get("motDePasse"));

            em.getTransaction().begin();
            em.merge(livreur);
            em.getTransaction().commit();

            mapper.writeValue(res.getWriter(), livreur);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
            mapper.writeValue(res.getWriter(), Map.of("error", e.getMessage()));
        } finally {
            em.close();
        }
    }

    // ===== DELETE =====
    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        Long id = Long.parseLong(path.substring(1));

        EntityManager em = JPAUtil.getEntityManager();
        try {
            Livreur livreur = em.find(Livreur.class, id);
            if (livreur == null) {
                res.setStatus(404);
                return;
            }

            em.getTransaction().begin();
            em.remove(livreur);
            em.getTransaction().commit();
            res.setStatus(204);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
        } finally {
            em.close();
        }
    }
}