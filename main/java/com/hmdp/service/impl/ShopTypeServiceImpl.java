package com.hmdp.service.impl;

import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

import static com.hmdp.utils.RedisConstants.CACHE_SHOP_TYPE_KEY;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;


    @Override
    public Result queryTypeList() {
        // 1.从redis中查询店铺列表
        String shopTypesJson = stringRedisTemplate.opsForValue().get(CACHE_SHOP_TYPE_KEY);
        // 2.判断是否存在
        if(StrUtil.isNotBlank(shopTypesJson)){
            // 3.存在，解析JSON为List<ShopType>，返回店铺列表
            List<ShopType> shopTypes = JSONUtil.toList(shopTypesJson,ShopType.class);
            return Result.ok(shopTypes);
        }
        // 4.不存在，查询数据库是否存在
        List<ShopType> shopTypeList = query().orderByAsc("sort").list();
        // 5.不存在，返回错误信息
        if(shopTypeList == null || shopTypeList.isEmpty()){
            return Result.fail("没有商铺类型！");
        }
        // 6.存在，将数据存到redis中
        String shopTypeStr = JSONUtil.toJsonStr(shopTypeList);
        stringRedisTemplate.opsForValue().set(CACHE_SHOP_TYPE_KEY,shopTypeStr);
        // 7.返回店铺列表
        return Result.ok(shopTypeList);
    }
}
