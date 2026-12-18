package com.yourname.mall.module.user.service;

import com.yourname.mall.module.user.dto.AddressDTO;
import com.yourname.mall.module.user.entity.UserAddress;

import java.util.List;

public interface AddressService {
    List<UserAddress> list();
    Long add(AddressDTO input);
    void update(long id, AddressDTO input);
    void setDefault(long id);
    void delete(long id);
}
