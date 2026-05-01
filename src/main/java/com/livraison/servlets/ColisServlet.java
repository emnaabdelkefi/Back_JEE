package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.livraison.entities.Colis;
import com.livraison.entities.Utilisateur;
import com.livraison.util.JPAUtil;
import jakarta.persistence.EntityManager;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/colis/*")
public class ColisServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        EntityManager em = JPAUtil.getEntityManager();

        try {
            if ("/stats".equals(path)) {
                handleStats(req, res, em);
                return;
            }

            if (path != null && path.length() > 1) {
                Long id = Long.parseLong(path.substring(1));
                Colis colis = em.find(Colis.class, id);
                if (colis == null) { res.setStatus(404); return; }
                mapper.writeValue(res.getWriter(), colis);
                return;
            }

            String q = req.getParameter("q");
            String gouvernorat = req.getParameter("gouvernorat");
            String expediteurId = req.getParameter("expediteurId");

            String jpql = "SELECT c FROM Colis c WHERE 1=1";
            if (q != null && !q.isEmpty())
                jpql += " AND (CAST(c.id AS string) LIKE :q OR c.description LIKE :q OR c.numeroSuivi LIKE :q OR c.nomDestinataire LIKE :q)";
            if (gouvernorat != null && !gouvernorat.isEmpty())
                jpql += " AND c.gouvernorat = :gouvernorat";
            if (expediteurId != null && !expediteurId.isEmpty())
                jpql += " AND c.expediteur.id = :expediteurId";

            var query = em.createQuery(jpql, Colis.class);
            if (q != null && !q.isEmpty()) query.setParameter("q", "%" + q + "%");
            if (gouvernorat != null && !gouvernorat.isEmpty()) query.setParameter("gouvernorat", gouvernorat);
            if (expediteurId != null && !expediteurId.isEmpty()) query.setParameter("expediteurId", Long.parseLong(expediteurId));

            mapper.writeValue(res.getWriter(), query.getResultList());

        } finally {
            em.close();
        }
    }

    private void handleStats(HttpServletRequest req, HttpServletResponse res,
                             EntityManager em) throws IOException {

        String periode = req.getParameter("periode");
        String gouvernorat = req.getParameter("gouvernorat");

        String base = "SELECT COUNT(c) FROM Colis c WHERE 1=1";
        if (gouvernorat != null && !gouvernorat.isEmpty())
            base += " AND c.gouvernorat = '" + gouvernorat + "'";

        LocalDate debut = null;
        if ("semaine".equals(periode)) debut = LocalDate.now().minusWeeks(1);
        else if ("mois".equals(periode)) debut = LocalDate.now().minusMonths(1);
        else if ("annee".equals(periode)) debut = LocalDate.now().minusYears(1);

        if (debut != null) base += " AND c.dateCreation >= :debut";

        Map<String, Object> stats = new HashMap<>();
        for (String statut : new String[]{"EN_ATTENTE", "AU_DEPOT", "EN_COURS", "LIVRE", "RETOUR"}) {
            var query = em.createQuery(base + " AND c.statut = :statut", Long.class)
                    .setParameter("statut", statut);
            if (debut != null) query.setParameter("debut", debut);
            stats.put(statut.toLowerCase(), query.getSingleResult());
        }

        var totalQuery = em.createQuery(base, Long.class);
        if (debut != null) totalQuery.setParameter("debut", debut);
        stats.put("total", totalQuery.getSingleResult());

        mapper.writeValue(res.getWriter(), stats);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        EntityManager em = JPAUtil.getEntityManager();
        try {
            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            Colis colis = new Colis();
            colis.setNomDestinataire((String) body.get("nomDestinataire"));
            colis.setDescription((String) body.get("description"));
            colis.setPrix(((Number) body.get("prix")).doubleValue());
            colis.setGouvernorat((String) body.get("gouvernorat"));
            colis.setVille((String) body.get("ville"));
            colis.setAdresse((String) body.get("adresse"));
            colis.setTelephone((String) body.get("telephone"));
            colis.setStatut("EN_ATTENTE");
            colis.setDateCreation(LocalDate.now());

            Long expediteurId = ((Number) body.get("expediteurId")).longValue();
            colis.setExpediteur(em.find(Utilisateur.class, expediteurId));
            colis.setNumeroSuivi(genererNumeroSuivi(em));

            em.getTransaction().begin();
            em.persist(colis);
            em.getTransaction().commit();

            res.setStatus(201);
            mapper.writeValue(res.getWriter(), colis);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
            mapper.writeValue(res.getWriter(), Map.of("error", e.getMessage()));
        } finally {
            em.close();
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        if (path == null || path.length() <= 1) { res.setStatus(400); return; }

        Long id = Long.parseLong(path.substring(1));
        EntityManager em = JPAUtil.getEntityManager();
        try {
            Colis colis = em.find(Colis.class, id);
            if (colis == null) { res.setStatus(404); return; }

            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            if (body.containsKey("statut")) colis.setStatut((String) body.get("statut"));
            if (body.containsKey("nomDestinataire")) colis.setNomDestinataire((String) body.get("nomDestinataire"));
            if (body.containsKey("description")) colis.setDescription((String) body.get("description"));
            if (body.containsKey("prix")) colis.setPrix(((Number) body.get("prix")).doubleValue());
            if (body.containsKey("gouvernorat")) colis.setGouvernorat((String) body.get("gouvernorat"));
            if (body.containsKey("ville")) colis.setVille((String) body.get("ville"));
            if (body.containsKey("adresse")) colis.setAdresse((String) body.get("adresse"));
            if (body.containsKey("telephone")) colis.setTelephone((String) body.get("telephone"));

            em.getTransaction().begin();
            em.merge(colis);
            em.getTransaction().commit();

            mapper.writeValue(res.getWriter(), colis);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
            mapper.writeValue(res.getWriter(), Map.of("error", e.getMessage()));
        } finally {
            em.close();
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        Long id = Long.parseLong(path.substring(1));
        EntityManager em = JPAUtil.getEntityManager();

        try {
            Colis colis = em.find(Colis.class, id);
            if (colis == null) { res.setStatus(404); return; }
            if (!"EN_ATTENTE".equals(colis.getStatut())) {
                res.setStatus(403);
                mapper.writeValue(res.getWriter(),
                        Map.of("error", "Suppression impossible : statut " + colis.getStatut()));
                return;
            }

            em.getTransaction().begin();
            em.remove(colis);
            em.getTransaction().commit();
            res.setStatus(204);

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
        } finally {
            em.close();
        }
    }

    private String genererNumeroSuivi(EntityManager em) {
        int annee = Year.now().getValue();
        Long count = em.createQuery("SELECT COUNT(c) FROM Colis c", Long.class).getSingleResult();
        return String.format("5GD-%d-%04d", annee, count + 1);
    }
}