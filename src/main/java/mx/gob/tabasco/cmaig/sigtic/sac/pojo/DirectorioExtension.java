package mx.gob.tabasco.cmaig.sigtic.sac.pojo;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Getter
@Setter
public class DirectorioExtension {
    @NotNull
    @Size(max = 20)
    @Pattern(regexp = "[0-9]*", message = "La extensión debe contener solo dígitos.")
    private String extension;
}
