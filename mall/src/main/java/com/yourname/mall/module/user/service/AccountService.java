package com.yourname.mall.module.user.service;

import com.yourname.mall.module.user.dto.PasswordDTO;
import com.yourname.mall.module.user.dto.ProfileDTO;

import java.util.List;
import java.util.Map;

public interface AccountService {
    void update(ProfileDTO profile);
    void password(PasswordDTO input);
    List<Map<String,Object>> summary();
    List<Map<String,Object>> marks(String kind);
    Boolean favorite(long id);
    void mark(String kind, long id);
    void unmark(String kind, long id);
    void clear();
}
