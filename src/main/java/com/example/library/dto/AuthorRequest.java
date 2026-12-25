package com.example.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Incoming data for creating or updating an author. */
public class AuthorRequest {

    @NotBlank(message = "{validation.author.firstName.required}")
    @Size(max = 50, message = "{validation.author.firstName.size}")
    private String firstName;

    @NotBlank(message = "{validation.author.lastName.required}")
    @Size(max = 50, message = "{validation.author.lastName.size}")
    private String lastName;

    @NotBlank(message = "{validation.author.email.required}")
    @Email(message = "{validation.author.email.invalid}")
    @Size(max = 100, message = "{validation.author.email.size}")
    private String email;

    @Min(value = 1000, message = "{validation.author.birthYear.min}")
    @Max(value = 2025, message = "{validation.author.birthYear.max}")
    private Integer birthYear;

    @Size(max = 60, message = "{validation.author.nationality.size}")
    private String nationality;

    @Size(max = 1000, message = "{validation.author.biography.size}")
    private String biography;

    public AuthorRequest() {
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getBirthYear() {
        return birthYear;
    }

    public void setBirthYear(Integer birthYear) {
        this.birthYear = birthYear;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public String getBiography() {
        return biography;
    }

    public void setBiography(String biography) {
        this.biography = biography;
    }
}
