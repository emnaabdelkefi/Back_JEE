package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.livraison.entities.Colis;
import com.livraison.entities.Livraison;
import com.livraison.entities.Livreur;
import com.livraison.util.JPAUtil;
import jakarta.persistence.EntityManager;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet("/livraisons/*")
public class LivraisonServlet extends HttpServlet {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        String path = req.getPathInfo();
        EntityManager em = JPAUtil.getEntityManager();

        try {
            if (path != null && path.length() > 1) {
                Long id = Long.parseLong(path.substring(1));
                Livraison liv = em.find(Livraison.class, id);
                if (liv == null) { res.setStatus(404); return; }
                mapper.writeValue(res.getWriter(), liv);
                return;
            }

            String livreurId = req.getParameter("livreurId");
            String aujourdhui = req.getParameter("aujourdhui");
            String dernieres24h = req.getParameter("dernieres24h");

            String jpql = "SELECT lv FROM Livraison lv WHERE 1=1";
            if (livreurId != null && !livreurId.isEmpty())
                jpql += " AND lv.livreur.id = :livreurId";
            if ("true".equals(aujourdhui))
                jpql += " AND lv.dateDebut = :today";
            if ("true".equals(dernieres24h))
                jpql += " AND lv.dateDebut >= :hier";

            var query = em.createQuery(jpql, Livraison.class);
            if (livreurId != null && !livreurId.isEmpty())
                query.setParameter("livreurId", Long.parseLong(livreurId));
            if ("true".equals(aujourdhui))
                query.setParameter("today", LocalDate.now());
            if ("true".equals(dernieres24h))
                query.setParameter("hier", LocalDate.now().minusDays(1));

            List<Livraison> liste = query.getResultList();
            List<Map<String, Object>> result = new ArrayList<>();

            for (Livraison lv : liste) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", lv.getId());
                map.put("dateDebut", lv.getDateDebut());
                map.put("dateFin", lv.getDateFin());

                if (lv.getLivreur() != null) {
                    Map<String, Object> livreur = new HashMap<>();
                    livreur.put("id", lv.getLivreur().getId());
                    livreur.put("nom", lv.getLivreur().getNom());
                    livreur.put("gouvernorat", lv.getLivreur().getGouvernorat());
                    map.put("livreur", livreur);
                }

                if (lv.getColis() != null) {
                    Map<String, Object> colis = new HashMap<>();
                    colis.put("id", lv.getColis().getId());
                    colis.put("numeroSuivi", lv.getColis().getNumeroSuivi());
                    colis.put("description", lv.getColis().getDescription());
                    colis.put("statut", lv.getColis().getStatut());
                    colis.put("nomDestinataire", lv.getColis().getNomDestinataire());
                    colis.put("gouvernorat", lv.getColis().getGouvernorat());
                    colis.put("ville", lv.getColis().getVille());
                    colis.put("adresse", lv.getColis().getAdresse());
                    colis.put("telephone", lv.getColis().getTelephone());
                    colis.put("prix", lv.getColis().getPrix());
                    map.put("colis", colis);
                }

                result.add(map);
            }

            mapper.writeValue(res.getWriter(), result);

        } finally {
            em.close();
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json");
        EntityManager em = JPAUtil.getEntityManager();

        try {
            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);

            Long livreurId = ((Number) body.get("livreurId")).longValue();
            List<Integer> colisIds = (List<Integer>) body.get("colisIds");

            Livreur livreur = em.find(Livreur.class, livreurId);
            if (livreur == null) {
                res.setStatus(404);
                mapper.writeValue(res.getWriter(), Map.of("error", "Livreur introuvable"));
                return;
            }

            em.getTransaction().begin();

            List<Livraison> livraisons = new ArrayList<>();
            List<String> erreurs = new ArrayList<>();

            for (Integer colisIdInt : colisIds) {
                Long colisId = colisIdInt.longValue();
                Colis colis = em.find(Colis.class, colisId);

                if (colis == null) {
                    erreurs.add("Colis " + colisId + " introuvable");
                    continue;
                }
                if (!"AU_DEPOT".equals(colis.getStatut())) {
                    erreurs.add("Colis " + colis.getNumeroSuivi() +
                            " n'est pas AU_DEPOT (statut: " + colis.getStatut() + ")");
                    continue;
                }
                if (!livreur.getGouvernorat().equals(colis.getGouvernorat())) {
                    erreurs.add("Colis " + colis.getNumeroSuivi() +
                            " est à " + colis.getGouvernorat() +
                            " mais livreur est à " + livreur.getGouvernorat());
                    continue;
                }
                if ("RETOUR".equals(colis.getStatut())) {
                    erreurs.add("Colis " + colis.getNumeroSuivi() + " est en RETOUR");
                    continue;
                }

                Livraison livraison = new Livraison();
                livraison.setLivreur(livreur);
                livraison.setColis(colis);
                livraison.setDateDebut(LocalDate.now());
                em.persist(livraison);

                colis.setStatut("EN_COURS");
                em.merge(colis);

                livraisons.add(livraison);
            }

            em.getTransaction().commit();

            Map<String, Object> response = new HashMap<>();
            response.put("livraisonsCreees", livraisons.size());
            response.put("erreurs", erreurs);

            res.setStatus(201);
            mapper.writeValue(res.getWriter(), response);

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
        Long id = Long.parseLong(path.substring(1).replace("/statut", ""));

        EntityManager em = JPAUtil.getEntityManager();
        try {
            Livraison livraison = em.find(Livraison.class, id);
            if (livraison == null) { res.setStatus(404); return; }

            Map<String, Object> body = mapper.readValue(req.getInputStream(), Map.class);
            String nouveauStatut = (String) body.get("statut");

            if (!List.of("LIVRE", "AU_DEPOT", "RETOUR").contains(nouveauStatut)) {
                res.setStatus(400);
                mapper.writeValue(res.getWriter(),
                        Map.of("error", "Statut invalide : " + nouveauStatut));
                return;
            }

            Colis colis = livraison.getColis();
            if ("RETOUR".equals(colis.getStatut())) {
                res.setStatus(403);
                mapper.writeValue(res.getWriter(),
                        Map.of("error", "Ce colis est déjà en RETOUR définitif"));
                return;
            }

            em.getTransaction().begin();

            colis.setStatut(nouveauStatut);
            em.merge(colis);

            if ("LIVRE".equals(nouveauStatut) || "RETOUR".equals(nouveauStatut)
                    || "AU_DEPOT".equals(nouveauStatut)) {
                livraison.setDateFin(LocalDate.now());
                em.merge(livraison);
            }

            em.getTransaction().commit();

            mapper.writeValue(res.getWriter(),
                    Map.of("message", "Statut mis à jour : " + nouveauStatut));

        } catch (Exception e) {
            em.getTransaction().rollback();
            res.setStatus(500);
            mapper.writeValue(res.getWriter(), Map.of("error", e.getMessage()));
        } finally {
            em.close();
        }
    }
}