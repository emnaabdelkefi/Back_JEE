package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.livraison.entities.Utilisateur;
import com.livraison.util.JPAUtil;
import jakarta.persistence.EntityManager;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet("/expediteurs/*")
public class ExpediteurServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper();

    // ===== GET =====
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        EntityManager em = JPAUtil.getEntityManager();

        try {
            // GET /expediteurs/{id}
            if (path != null && path.length() > 1) {
                Long id = Long.parseLong(path.substring(1));
                Utilisateur exp = em.find(Utilisateur.class, id);
                if (exp == null || !"EXPEDITEUR".equals(exp.getRole())) {
                    res.setStatus(404);
                    return;
                }
                mapper.writeValue(res.getWriter(), exp);
                return;
            }

            // GET /expediteurs
            List<Utilisateur> liste = em.createQuery(
                    "SELECT u FROM Utilisateur u WHERE u.role = 'EXPEDITEUR'",
                    Utilisateur.class).getResultList();
            mapper.writeValue(res.getWriter(), liste);

        } finally {
            em.close();
        }
    }

    // ===== POST =====
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        EntityManager em = JPAUtil.getEntityManager();

        try {
            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            // Vérifier email unique
            Long count = em.createQuery(
                            "SELECT COUNT(u) FROM Utilisateur u WHERE u.email = :email",
                            Long.class)
                    .setParameter("email", body.get("email"))
                    .getSingleResult();

            if (count > 0) {
                res.setStatus(409);
                mapper.writeValue(res.getWriter(),
                        Map.of("error", "Email déjà utilisé"));
                return;
            }

            Utilisateur exp = new Utilisateur();
            exp.setNom((String) body.get("nom"));
            exp.setEmail((String) body.get("email"));
            exp.setMotDePasse((String) body.get("motDePasse"));
            exp.setRole("EXPEDITEUR");

            em.getTransaction().begin();
            em.persist(exp);
            em.getTransaction().commit();

            res.setStatus(201);
            mapper.writeValue(res.getWriter(), exp);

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
            Utilisateur exp = em.find(Utilisateur.class, id);
            if (exp == null || !"EXPEDITEUR".equals(exp.getRole())) {
                res.setStatus(404);
                return;
            }

            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            if (body.containsKey("nom")) exp.setNom((String) body.get("nom"));
            if (body.containsKey("email")) exp.setEmail((String) body.get("email"));
            if (body.containsKey("motDePasse")) exp.setMotDePasse((String) body.get("motDePasse"));

            em.getTransaction().begin();
            em.merge(exp);
            em.getTransaction().commit();

            mapper.writeValue(res.getWriter(), exp);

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
            Utilisateur exp = em.find(Utilisateur.class, id);
            if (exp == null || !"EXPEDITEUR".equals(exp.getRole())) {
                res.setStatus(404);
                return;
            }

            em.getTransaction().begin();
            em.remove(exp);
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