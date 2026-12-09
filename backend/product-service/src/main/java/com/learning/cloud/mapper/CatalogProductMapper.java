package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.CatalogProduct;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CatalogProductMapper extends BaseMapper<CatalogProduct> {}
