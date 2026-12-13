package com.example.library.dto;

import com.example.library.entity.Author;

/** Outgoing representation of an author. */
public record AuthorResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        Integer birthYear,
        String nationality,
        String biography,
        int bookCount) {

    public static AuthorResponse from(Author author) {
        return new AuthorResponse(
                author.getId(),
                author.getFirstName(),
                author.getLastName(),
                author.getFullName(),
                author.getEmail(),
                author.getBirthYear(),
                author.getNationality(),
                author.getBiography(),
                author.getBooks().size());
    }
}
