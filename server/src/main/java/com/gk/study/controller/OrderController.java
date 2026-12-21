package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Order;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/order")
public class OrderController {

    private final static Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Autowired
    OrderService service;

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(){
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以查看全部订单");
        }
        List<Order> list =  service.getOrderList();

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    // 用户订单
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/userOrderList", method = RequestMethod.GET)
    public APIResponse userOrderList(String userId, String status){
        String targetUserId = AuthContext.isPlatformAdmin() && userId != null && !userId.trim().isEmpty()
                ? userId.trim() : AuthContext.userId();
        List<Order> list =  service.getUserOrderList(targetUserId, status);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Order order) throws IOException {
        if (order == null || order.getThingId() == null || order.getThingId().trim().isEmpty()) {
            return new APIResponse(ResponeCode.FAIL, "缺少岗位标识");
        }
        // 订单归属以登录态为准，不能用表单里的 userId 冒充他人下单。
        order.setUserId(AuthContext.userId());
        service.createOrder(order);
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (ids == null || ids.trim().isEmpty()) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的订单");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            service.deleteOrder(id);
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Order order) throws IOException {
        if (order == null || order.getId() == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少订单标识");
        }
        Order existing = service.getOrderById(String.valueOf(order.getId()));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "订单不存在");
        }
        if (!AuthContext.isPlatformAdmin() && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的订单");
        }
        order.setUserId(existing.getUserId());
        if (!AuthContext.isPlatformAdmin()) {
            // 普通用户只能修改收货信息和备注，不能伪造支付状态或篡改订单主体。
            order.setStatus(null);
            order.setOrderTime(null);
            order.setPayTime(null);
            order.setThingId(null);
            order.setCount(null);
            order.setOrderNumber(null);
        }
        service.updateOrder(order);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/cancelOrder", method = RequestMethod.POST)
    @Transactional
    public APIResponse cancelOrder(Long id) throws IOException {
        Order order = new Order();
        order.setId(id);
        order.setStatus("7"); // 7=取消
        service.updateOrder(order);
        return new APIResponse(ResponeCode.SUCCESS, "取消成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/cancelUserOrder", method = RequestMethod.POST)
    @Transactional
    public APIResponse cancelUserOrder(Long id) throws IOException {
        if (id == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少订单标识");
        }
        Order existing = service.getOrderById(String.valueOf(id));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "订单不存在");
        }
        if (!AuthContext.isPlatformAdmin() && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能取消本人的订单");
        }
        if (!"1".equals(existing.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "当前订单状态不能取消");
        }
        Order order = new Order();
        order.setId(id);
        order.setStatus("7"); // 7=取消
        service.updateOrder(order);
        return new APIResponse(ResponeCode.SUCCESS, "取消成功");
    }

}
