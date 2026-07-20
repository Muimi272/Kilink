package club.muimi.kilink.dto;

import lombok.*;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminProfile {
    private String name;
    private String password;
    private String newName;
    private String newPassword;
}
