package com.helpdesk.entity;
import jakarta.persistence.*;import java.time.*;
@Entity @Table(name="ticket_attachments") public class Attachment{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;@ManyToOne public Ticket ticket;public String originalName;public String storedName;public String contentType;public long size;public LocalDateTime uploadedAt=LocalDateTime.now();}