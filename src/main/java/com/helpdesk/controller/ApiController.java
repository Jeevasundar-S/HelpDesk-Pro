package com.helpdesk.controller;

import org.springframework.transaction.annotation.Transactional;
import com.helpdesk.entity.*;
import com.helpdesk.repo.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.multipart.MultipartFile;
import java.time.*;
import java.util.*;
import java.nio.file.*;
import java.util.stream.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    final UserRepository users;
    final TicketRepository tickets;
    final MessageRepository messages;
    final HistoryRepository histories;
    final AttachmentRepository attachments;
    final BCryptPasswordEncoder encoder;
    @Value("${app.upload-dir:uploads}")
    String uploadDir;

    ApiController(UserRepository u, TicketRepository t, MessageRepository m, HistoryRepository h,
            AttachmentRepository a, BCryptPasswordEncoder e) {
        users = u;
        tickets = t;
        messages = m;
        histories = h;
        attachments = a;
        encoder = e;
    }

    User me(HttpSession s) {
        Long id = (Long) s.getAttribute("uid");
        return id == null ? null : users.findById(id).orElse(null);
    }

    boolean staff(User u) {
        return u != null && List.of("ADMIN", "TEAM_LEAD", "AGENT").contains(u.role);
    }

    Map<String, Object> uv(User u) {
        return Map.of("id", u.id, "username", u.username, "fullName", u.fullName, "email", u.email, "role", u.role);
    }

    ResponseEntity<?> no() {
        return ResponseEntity.status(401).body(Map.of("error", "Please sign in"));
    }

    Ticket ticket(Long id) {
        return tickets.findById(id).orElseThrow();
    }

    void log(Ticket t, User u, String action, String details) {
        TicketHistory h = new TicketHistory();
        h.ticket = t;
        h.actor = u;
        h.action = action;
        h.details = details;
        histories.save(h);
    }

    Map<String, Object> tv(Ticket t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.id);
        m.put("ticketNumber", t.ticketNumber);
        m.put("subject", t.subject);
        m.put("description", t.description);
        m.put("category", t.category);
        m.put("priority", t.priority);
        m.put("status", t.status);
        m.put("requester", uv(t.requester));
        m.put("assignedTo", t.assignedTo == null ? null : uv(t.assignedTo));
        m.put("createdAt", t.createdAt);
        m.put("updatedAt", t.updatedAt);
        m.put("dueAt", t.dueAt);
        return m;
    }

    @PostMapping("/auth/login")
    ResponseEntity<?> login(@RequestBody Map<String, String> b, HttpSession s) {
        User u = users.findByUsername(b.getOrDefault("username", "")).orElse(null);
        if (u == null || !u.active || !encoder.matches(b.getOrDefault("password", ""), u.password))
            return ResponseEntity.status(401).body(Map.of("error", "Invalid username or password"));
        s.setAttribute("uid", u.id);
        return ResponseEntity.ok(uv(u));
    }

    @PostMapping("/auth/logout")
    Map<String, String> logout(HttpSession s) {
        s.invalidate();
        return Map.of("message", "Logged out");
    }

    @GetMapping("/auth/me")
    ResponseEntity<?> current(HttpSession s) {
        User u = me(s);
        return u == null ? no() : ResponseEntity.ok(uv(u));
    }

    @GetMapping("/users")
    ResponseEntity<?> userList(HttpSession s) {
        User u = me(s);
        if (!staff(u))
            return no();
        return ResponseEntity.ok(users.findAll().stream().filter(x -> x.active).map(this::uv).toList());
    }

    @PostMapping(value = "/tickets", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<?> create(@RequestParam String subject, @RequestParam String description,
            @RequestParam String category, @RequestParam(defaultValue = "MEDIUM") String priority,
            @RequestParam(required = false) MultipartFile file, HttpSession s) throws Exception {
        User u = me(s);
        if (u == null)
            return no();
        if (subject.isBlank() || description.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Subject and description are required"));
        Ticket t = new Ticket();
        t.subject = subject;
        t.description = description;
        t.category = category;
        t.priority = List.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(priority) ? priority : "MEDIUM";
        t.requester = u;
        t.dueAt = LocalDateTime.now().plusDays(priority.equals("URGENT") ? 1 : 3);
        t = tickets.save(t);
        t.ticketNumber = String.format("HD-%d-%05d", Year.now().getValue(), t.id);
        tickets.save(t);
        log(t, u, "CREATED", "Ticket created");
        if (file != null && !file.isEmpty()) {
            String type = file.getContentType() == null ? "" : file.getContentType();
            if (file.getSize() > 5242880
                    || !(type.startsWith("image/") || type.equals("application/pdf") || type.startsWith("text/")))
                return ResponseEntity.badRequest().body(Map.of("error", "Allowed: image, PDF or text file up to 5 MB"));
            Path dir = Paths.get(uploadDir);
            Files.createDirectories(dir);
            String stored = UUID.randomUUID() + "_" + Path.of(file.getOriginalFilename()).getFileName();
            Files.copy(file.getInputStream(), dir.resolve(stored));
            Attachment a = new Attachment();
            a.ticket = t;
            a.originalName = file.getOriginalFilename();
            a.storedName = stored;
            a.contentType = type;
            a.size = file.getSize();
            attachments.save(a);
        }
        return ResponseEntity.ok(tv(t));
    }

    @GetMapping("/tickets")
    ResponseEntity<?> list(@RequestParam(required = false) String q, @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority, @RequestParam(required = false) String category,
            @RequestParam(required = false) Long assignedTo, HttpSession s) {
        User u = me(s);
        if (u == null)
            return no();
        Stream<Ticket> st = tickets.findAll().stream();
        if (!staff(u))
            st = st.filter(t -> t.requester.id.equals(u.id));
        if (q != null && !q.isBlank())
            st = st.filter(t -> t.ticketNumber.toLowerCase().contains(q.toLowerCase())
                    || t.subject.toLowerCase().contains(q.toLowerCase()));
        if (status != null && !status.isBlank())
            st = st.filter(t -> t.status.equals(status));
        if (priority != null && !priority.isBlank())
            st = st.filter(t -> t.priority.equals(priority));
        if (category != null && !category.isBlank())
            st = st.filter(t -> t.category.equals(category));
        if (assignedTo != null)
            st = st.filter(t -> t.assignedTo != null && t.assignedTo.id.equals(assignedTo));
        return ResponseEntity
                .ok(st.sorted(Comparator.comparing((Ticket t) -> t.updatedAt).reversed()).map(this::tv).toList());
    }

    @GetMapping("/tickets/{id}")
    ResponseEntity<?> detail(@PathVariable Long id, HttpSession s) {
        User u = me(s);
        if (u == null)
            return no();
        Ticket t = ticket(id);
        if (!staff(u) && !t.requester.id.equals(u.id))
            return ResponseEntity.status(403).body(Map.of("error", "Access denied"));
        Map<String, Object> out = tv(t);
        out.put("messages",
                messages.findByTicketIdOrderByCreatedAtAsc(id).stream()
                        .map(m -> Map.of("id", m.id, "body", m.body, "author", uv(m.author), "createdAt", m.createdAt))
                        .toList());
        out.put("history",
                histories.findByTicketIdOrderByCreatedAtDesc(id).stream()
                        .map(h -> Map.of("id", h.id, "action", h.action, "details", h.details == null ? "" : h.details,
                                "actor", h.actor.fullName, "createdAt", h.createdAt))
                        .toList());
        out.put("attachments",
                attachments.findByTicketId(id).stream().map(a -> Map.of("id", a.id, "name", a.originalName)).toList());
        return ResponseEntity.ok(out);
    }

    @PostMapping("/tickets/{id}/messages")
    ResponseEntity<?> comment(@PathVariable Long id, @RequestBody Map<String, String> b, HttpSession s) {
        User u = me(s);
        if (u == null)
            return no();
        Ticket t = ticket(id);
        if (!staff(u) && !t.requester.id.equals(u.id))
            return ResponseEntity.status(403).build();
        String body = b.getOrDefault("body", "").trim();
        if (body.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", "Message is required"));
        Message m = new Message();
        m.ticket = t;
        m.author = u;
        m.body = body;
        messages.save(m);
        t.updatedAt = LocalDateTime.now();
        tickets.save(t);
        log(t, u, "COMMENT", "Comment added");
        return ResponseEntity.ok(Map.of("message", "Added"));
    }

    @PatchMapping("/tickets/{id}")
    ResponseEntity<?> update(@PathVariable Long id, @RequestBody Map<String, String> b, HttpSession s) {
        User u = me(s);
        if (!staff(u))
            return no();
        Ticket t = ticket(id);
        if (b.containsKey("status")) {
            String n = b.get("status");
            Map<String, List<String>> rules = Map.of("OPEN", List.of("ASSIGNED", "IN_PROGRESS"), "ASSIGNED",
                    List.of("IN_PROGRESS", "WAITING_FOR_REQUESTER", "OPEN"), "IN_PROGRESS",
                    List.of("WAITING_FOR_REQUESTER", "RESOLVED", "ASSIGNED"), "WAITING_FOR_REQUESTER",
                    List.of("IN_PROGRESS", "RESOLVED"), "RESOLVED", List.of("IN_PROGRESS"));
            if (!rules.getOrDefault(t.status, List.of()).contains(n))
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid status transition"));
            String old = t.status;
            t.status = n;
            if (n.equals("RESOLVED"))
                t.resolvedAt = LocalDateTime.now();
            log(t, u, "STATUS", old + " → " + n);
        }
        if (b.containsKey("priority")) {
            String p = b.get("priority");
            if (!List.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(p))
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid priority"));
            t.priority = p;
            log(t, u, "PRIORITY", p);
        }
        if (b.containsKey("assignedTo")) {
            User a = users.findById(Long.valueOf(b.get("assignedTo"))).orElseThrow();
            if (!staff(a))
                return ResponseEntity.badRequest().body(Map.of("error", "Assignee must be staff"));
            t.assignedTo = a;
            if (t.status.equals("OPEN"))
                t.status = "ASSIGNED";
            log(t, u, "ASSIGNED", "Assigned to " + a.fullName);
        }
        t.updatedAt = LocalDateTime.now();
        tickets.save(t);
        return ResponseEntity.ok(tv(t));
    }

    @GetMapping("/dashboard")
    ResponseEntity<?> dashboard(HttpSession s) {
        User u = me(s);
        if (!staff(u))
            return no();
        List<Ticket> all = tickets.findAll();
        long pending = all.stream().filter(t -> !t.status.equals("RESOLVED")).count(), overdue = all.stream()
                .filter(t -> !t.status.equals("RESOLVED") && t.dueAt != null && t.dueAt.isBefore(LocalDateTime.now()))
                .count();
        List<Map<String, Object>> work = users.findAll().stream()
                .filter(x -> x.role.equals("AGENT") || x.role.equals("TEAM_LEAD"))
                .map(x -> Map.<String, Object>of("name", x.fullName, "count", all.stream().filter(
                        t -> t.assignedTo != null && t.assignedTo.id.equals(x.id) && !t.status.equals("RESOLVED"))
                        .count()))
                .toList();
        return ResponseEntity.ok(Map.of("total", all.size(), "pending", pending, "overdue", overdue, "resolved",
                all.size() - pending, "workload", work));
    }

    @GetMapping("/attachments/{id}")
    ResponseEntity<?> download(@PathVariable Long id, HttpSession s) throws Exception {
        User u = me(s);
        if (u == null)
            return no();
        Attachment a = attachments.findById(id).orElseThrow();
        if (!staff(u) && !a.ticket.requester.id.equals(u.id))
            return ResponseEntity.status(403).build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(a.contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + a.originalName.replace("\"", "") + "\"")
                .body(Files.readAllBytes(Paths.get(uploadDir).resolve(a.storedName)));
    }

    @PostMapping("/users")
    ResponseEntity<?> addUser(@RequestBody Map<String, String> b, HttpSession s) {
        User actor = me(s);
        if (actor == null || !actor.role.equals("ADMIN"))
            return no();
        String role = b.getOrDefault("role", "REQUESTER");
        if (!List.of("REQUESTER", "AGENT", "TEAM_LEAD", "ADMIN").contains(role))
            return ResponseEntity.badRequest().build();
        if (users.findByUsername(b.get("username")).isPresent())
            return ResponseEntity.badRequest().body(Map.of("error", "Username exists"));
        User u = new User();
        u.username = b.get("username");
        u.fullName = b.get("fullName");
        u.email = b.get("email");
        u.password = encoder.encode(b.getOrDefault("password", "Password@123"));
        u.role = role;
        users.save(u);
        return ResponseEntity.ok(uv(u));
    }

@DeleteMapping("/tickets/{id}")
@Transactional
ResponseEntity<?> deleteTicket(@PathVariable Long id, HttpSession s) {

    User u = me(s);

    // Only Team Lead and Admin can delete tickets
    if (u == null) {
        return no();
    }

    if (!u.role.equals("TEAM_LEAD") && !u.role.equals("ADMIN")) {
        return ResponseEntity.status(403)
                .body(Map.of("error", "Only Team Lead or Admin can delete tickets"));
    }

    // Check whether ticket exists
    Ticket t = tickets.findById(id).orElse(null);

    if (t == null) {
        return ResponseEntity.notFound().build();
    }

    // Only resolved tickets can be deleted
    if (!t.status.equals("RESOLVED")) {
        return ResponseEntity.badRequest()
                .body(Map.of("error", "Only resolved tickets can be deleted"));
    }

    // Remove related records first
    messages.deleteAll(messages.findByTicketIdOrderByCreatedAtAsc(id));
    histories.deleteAll(histories.findByTicketIdOrderByCreatedAtDesc(id));

    List<Attachment> ticketAttachments = attachments.findByTicketId(id);

    for (Attachment a : ticketAttachments) {
        try {
            Files.deleteIfExists(Paths.get(uploadDir).resolve(a.storedName));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Could not remove ticket attachment"));
        }
    }

    attachments.deleteAll(ticketAttachments);

    // Finally remove the ticket
    tickets.delete(t);

    return ResponseEntity.ok(Map.of("message", "Ticket deleted successfully"));
}

}