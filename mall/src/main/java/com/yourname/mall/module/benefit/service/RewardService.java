package com.yourname.mall.module.benefit.service;

import java.util.Map;

public interface RewardService {
    void checkIn();
    Map<String,Object> mine(int pageNo);
    Map<String,Object> member(long id, int pageNo);
}
