package club.muimi.kilink.dto;

import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class IpObject {
    private String ip;
    private String message;
    private boolean success;
    private Integer code;


}
