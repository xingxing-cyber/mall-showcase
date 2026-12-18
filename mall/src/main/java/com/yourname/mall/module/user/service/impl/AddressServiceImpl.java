package com.yourname.mall.module.user.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.user.dto.AddressDTO;
import com.yourname.mall.module.user.entity.UserAddress;
import com.yourname.mall.module.user.mapper.DefaultAddressMapper;
import com.yourname.mall.module.user.mapper.UserAddressMapper;
import com.yourname.mall.module.user.service.AddressService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {
    private final UserAddressMapper addresses;
    private final DefaultAddressMapper defaults;

    @Override
    public List<UserAddress> list() {
        return addresses.selectList(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, UserContext.requireUserId()).orderByDesc(UserAddress::getIsDefault).orderByDesc(UserAddress::getId));
    }

    @Override
    public Long add(AddressDTO input) {
        UserAddress row = map(input);
        addresses.insert(row);
        return row.getId();
    }

    private UserAddress map(AddressDTO input) {
        UserAddress row = new UserAddress();
        row.setUserId(UserContext.requireUserId());
        row.setReceiver(input.receiver());
        row.setPhone(input.phone());
        row.setProvince(input.province());
        row.setCity(input.city());
        row.setDistrict(input.district());
        row.setDetail(input.detail());
        return row;
    }

    @Override
    public void update(long id, AddressDTO input) {
        int affected = addresses.update(map(input), Wrappers.<UserAddress>lambdaUpdate().eq(UserAddress::getId,id)
                .eq(UserAddress::getUserId, UserContext.requireUserId()));
        if (affected==0) throw BusinessException.of(ResultCode.ADDRESS_NOT_FOUND,"地址不存在");
    }

    @Override
    @Transactional
    public void setDefault(long id) {
        long user = UserContext.requireUserId();
        defaults.lockUser(user);
        defaults.clearDefaults(user);
        if (defaults.setDefault(user, id)==0)
            throw BusinessException.of(ResultCode.ADDRESS_NOT_FOUND,"地址不存在");
    }

    @Override
    public void delete(long id) {
        addresses.delete(Wrappers.<UserAddress>lambdaQuery().eq(UserAddress::getId,id)
                .eq(UserAddress::getUserId,UserContext.requireUserId()));
    }
}
