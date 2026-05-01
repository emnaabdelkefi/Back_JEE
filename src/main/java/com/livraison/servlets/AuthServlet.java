package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.livraison.entities.Livreur;
import com.livraison.entities.Utilisateur;
import com.livraison.util.JPAUtil;
import jakarta.persistence.EntityManager;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@WebServlet("/auth/*")
public class AuthServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();

        if ("/login".equals(path)) {
            handleLogin(req, res);
        } else {
            res.setStatus(404);
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        Map<String, String> body = mapper.readValue(req.getInputStream(), Map.class);
        String email = body.get("email");
        String motDePasse = body.get("motDePasse");

        EntityManager em = JPAUtil.getEntityManager();
        try {
            Utilisateur user = em.createQuery(
                            "SELECT u FROM Utilisateur u WHERE u.email = :email " +
                                    "AND u.motDePasse = :mdp", Utilisateur.class)
                    .setParameter("email", email)
                    .setParameter("mdp", motDePasse)
                    .getSingleResult();

            // Construire la réponse
            Map<String, Object> response = new HashMap<>();
            response.put("id", user.getId());
            response.put("nom", user.getNom());
            response.put("email", user.getEmail());
            response.put("role", user.getRole());

            // Ajouter gouvernorat si livreur
            if (user instanceof Livreur) {
                response.put("gouvernorat", ((Livreur) user).getGouvernorat());
            }

            // Token simple : id_role_timestamp
            String token = user.getId() + "_" + user.getRole() + "_" +
                    System.currentTimeMillis();
            response.put("token", token);
            response.put("expiration", System.currentTimeMillis() + 3600000); // 1h

            res.setStatus(200);
            mapper.writeValue(res.getWriter(), response);

        } catch (Exception e) {
            res.setStatus(401);
            mapper.writeValue(res.getWriter(),
                    Map.of("error", "Email ou mot de passe incorrect"));
        } finally {
            em.close();
        }
    }
}