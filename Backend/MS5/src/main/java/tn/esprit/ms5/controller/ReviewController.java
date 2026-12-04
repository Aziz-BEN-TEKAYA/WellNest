package tn.esprit.ms5.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.ms5.dto.review.ReviewRequest;
import tn.esprit.ms5.dto.review.ReviewResponse;
import tn.esprit.ms5.service.ReviewService;

/** Avis sur les activites terminees. Aucune regle metier ici : tout est dans ReviewService. */
@RestController
@RequestMapping("/api")
@Tag(name = "Avis", description = "Avis (note de 1 a 5) des participants sur une activite terminee. "
        + "Seul l'auteur modifie ou supprime son avis. ADMIN : aucun acces.")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/activities/{activityId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Laisser un avis",
            description = "Participant ACCEPTED (retraite ou aidant), activite non annulee et terminee. Un avis par participation.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Avis enregistre"),
            @ApiResponse(responseCode = "400", description = "Note invalide"),
            @ApiResponse(responseCode = "403", description = "Pas un participant accepte, organisateur ou specialiste"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable (ou INVITATION_ONLY non accessible)"),
            @ApiResponse(responseCode = "409", description = "Activite non terminee ou annulee, ou avis deja laisse")
    })
    public ReviewResponse create(@PathVariable("activityId") Long activityId,
                                 @Valid @RequestBody ReviewRequest request) {
        return reviewService.createReview(activityId, request);
    }

    @GetMapping("/activities/{activityId}/reviews")
    @Operation(summary = "Avis d'une activite",
            description = "INVITATION_ONLY : seulement l'organisateur et ses participants acceptes.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des avis"),
            @ApiResponse(responseCode = "404", description = "Activite introuvable ou non visible")
    })
    public List<ReviewResponse> listForActivity(@PathVariable("activityId") Long activityId) {
        return reviewService.listForActivity(activityId);
    }

    @GetMapping("/reviews/mine")
    @Operation(summary = "Mes avis")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "Liste de mes avis"))
    public List<ReviewResponse> mine() {
        return reviewService.listMine();
    }

    @PutMapping("/reviews/{id}")
    @Operation(summary = "Modifier mon avis")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Avis modifie"),
            @ApiResponse(responseCode = "400", description = "Note invalide"),
            @ApiResponse(responseCode = "403", description = "Pas l'auteur"),
            @ApiResponse(responseCode = "404", description = "Avis introuvable")
    })
    public ReviewResponse update(@PathVariable("id") Long id, @Valid @RequestBody ReviewRequest request) {
        return reviewService.updateReview(id, request);
    }

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer mon avis", description = "Suppression physique ; un nouvel avis reste possible ensuite.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Avis supprime"),
            @ApiResponse(responseCode = "403", description = "Pas l'auteur"),
            @ApiResponse(responseCode = "404", description = "Avis introuvable")
    })
    public void delete(@PathVariable("id") Long id) {
        reviewService.deleteReview(id);
    }
}