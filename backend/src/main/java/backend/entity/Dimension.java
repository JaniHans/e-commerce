package backend.entity;

import jakarta.persistence.Embeddable;


@Embeddable
public class Dimension {

    private Integer width;
    private Integer height;

    protected Dimension() {

    }
}
