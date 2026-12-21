package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Address;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.AddressService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 收货/联系地址。
 *
 * <p><b>本次修掉的问题：</b></p>
 * <ol>
 *   <li><b>四个接口全部没有权限校验</b>：任何人（无需登录）都能按 userId 查到
 *       别人的姓名、手机号、详细地址 —— 这是最典型的个人信息泄露；
 *       不带参数还能批量删地址。现已统一要求登录，并且 userId 只认登录态。</li>
 *   <li><b>必现的空指针</b>：{@code address.getDef().equals("1")} 在前端未提交
 *       def 字段时直接 NPE，接口 500。已改为 {@code "1".equals(...)} 常量在前。</li>
 *   <li>顺手清掉调试用的 {@code System.out.println}。</li>
 * </ol>
 */
@RestController
@RequestMapping("/address")
public class AddressController {

    private final static Logger logger = LoggerFactory.getLogger(AddressController.class);

    @Autowired
    AddressService service;

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(String userId){
        // 只允许查自己的地址（管理级可代查）
        String targetUserId = AuthContext.isPlatformAdmin() && !StringUtils.isEmpty(userId)
                ? userId : AuthContext.userId();
        List<Address> list =  service.getAddressList(targetUserId);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Address address) throws IOException {
        // 归属人一律取登录态，避免给别人的 userId 塞地址
        address.setUserId(AuthContext.userId());
        if ("1".equals(address.getDef())) {
            // 其它置0
            List<Address> list =  service.getAddressList(address.getUserId());
            for(Address address1: list) {
                address1.setDef("0");
                service.updateAddress(address1);
            }
        }
        service.createAddress(address);
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的地址");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            String addressId = id == null ? "" : id.trim();
            if (addressId.isEmpty()) {
                continue;
            }
            Address address = service.getAddressById(addressId);
            if (address == null) {
                continue;
            }
            if (!AuthContext.isPlatformAdmin() && !AuthContext.userId().equals(address.getUserId())) {
                logger.warn("越权删除地址被拒绝 userId={} addressId={}", AuthContext.userId(), addressId);
                continue;
            }
            service.deleteAddress(addressId);
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Address address) throws IOException {
        if (address == null || address.getId() == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少地址标识");
        }
        Address existing = service.getAddressById(String.valueOf(address.getId()));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "地址不存在");
        }
        if (!AuthContext.isPlatformAdmin() && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的地址");
        }
        address.setUserId(AuthContext.isPlatformAdmin() ? existing.getUserId() : AuthContext.userId());
        if ("1".equals(address.getDef())) {
            // 其它置0
            List<Address> list =  service.getAddressList(address.getUserId());
            for(Address address1: list) {
                address1.setDef("0");
                service.updateAddress(address1);
            }
        }
        service.updateAddress(address);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

}
