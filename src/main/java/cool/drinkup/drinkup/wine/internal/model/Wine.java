package cool.drinkup.drinkup.wine.internal.model;

import cool.drinkup.drinkup.favorite.spi.ObjectType;
import cool.drinkup.drinkup.shared.enums.CardStyleEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "wine")
@Getter
@Setter
public class Wine implements cool.drinkup.drinkup.shared.dto.Wine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String nameEn;

    @Column(columnDefinition = "LONGTEXT")
    private String description;

    private String baseIngredient;

    @Column(columnDefinition = "json")
    @JdbcTypeCode(SqlTypes.JSON)
    private String ingredients;

    @Column(columnDefinition = "LONGTEXT")
    private String ingredientOverview;

    @Column(columnDefinition = "LONGTEXT")
    private String ingredientAlcoholOverview;

    @Column(columnDefinition = "LONGTEXT")
    private String method;

    private String garnish;
    private String glassware;

    @Column(columnDefinition = "LONGTEXT")
    private String flavor;

    @Column(columnDefinition = "LONGTEXT")
    private String mixology;
    private String preparationTime;
    private String alcoholContent;
    private String calories;
    private String invented;
    private String tagMainBaseSpirit;

    @Column(columnDefinition = "json")
    @JdbcTypeCode(SqlTypes.JSON)
    private String tagBaseSpirit;

    private String tagGlass;
    private String tagMixology;
    private String tagCocktailType;

    @Column(columnDefinition = "json")
    @JdbcTypeCode(SqlTypes.JSON)
    private String tagFlavor;

    private String tagComplexity;
    private String tagAbv;
    private String tagIba;

    @Column(columnDefinition = "json")
    @JdbcTypeCode(SqlTypes.JSON)
    private String tagsOthers;

    private String primaryTaste;

    @Column(columnDefinition = "LONGTEXT")
    private String aromaProfile;

    @Column(columnDefinition = "LONGTEXT")
    private String mouthfeel;

    private String image;
    private String cardImage;
    private String processedImage;

    @Enumerated(EnumType.STRING)
    private CardStyleEnum cardStyle;

    @Column(name = "favorite_count", columnDefinition = "INT DEFAULT 0")
    private Integer favoriteCount = 0;

    @Transient
    private ObjectType favoriteType = ObjectType.WINE;

    @Override
    public String getId() {
        return id.toString();
    }
}
