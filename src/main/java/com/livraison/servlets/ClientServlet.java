package com.livraison.servlets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.livraison.entities.Client;
import com.livraison.util.JPAUtil;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.List;

@WebServlet("/clients/*")
public class ClientServlet extends HttpServlet {

    private ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        var em = JPAUtil.getEntityManager();
        List<Client> clients = em.createQuery("SELECT c FROM Client c", Client.class).getResultList();
        em.close();

        resp.setContentType("application/json");
        resp.getWriter().write(mapper.writeValueAsString(clients));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Client client = mapper.readValue(req.getInputStream(), Client.class);

        var em = JPAUtil.getEntityManager();
        em.getTransaction().begin();
        em.persist(client);
        em.getTransaction().commit();
        em.close();

        resp.setContentType("application/json");
        resp.setStatus(201);
        resp.getWriter().write(mapper.writeValueAsString(client));
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Long id = Long.parseLong(req.getPathInfo().substring(1));

        var em = JPAUtil.getEntityManager();
        em.getTransaction().begin();
        Client client = em.find(Client.class, id);
        if (client != null) em.remove(client);
        em.getTransaction().commit();
        em.close();

        resp.setStatus(204);
    }
}