package com.bupt.charging.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import javax.persistence.*;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 系统用户 — 统一车主和管理员
 * 对应领域模型：Owner（车主）、Admin（管理员）
 * 角色通过 role 枚举区分，Spring Security 据此鉴权
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 登录用户名 */
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /** 加密密码 */
    @Column(nullable = false)
    private String password;

    /** 姓名 */
    @Column(nullable = false, length = 50)
    private String name;

    /** 联系电话 */
    @Column(length = 20)
    private String phone;

    /** 角色：车主 / 管理员 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private UserRole role;

    /** 名下车辆（仅车主） */
    @OneToMany(mappedBy = "owner")
    @JsonIgnore
    private List<Vehicle> vehicles = new ArrayList<>();

    /** 提交的充电请求（仅车主） */
    @OneToMany(mappedBy = "submitter")
    private List<ChargingRequest> chargingRequests = new ArrayList<>();

    /** 报告的故障（仅管理员可报告） */
    @OneToMany(mappedBy = "reportedBy")
    private List<FaultRecord> reportedFaults = new ArrayList<>();
}
