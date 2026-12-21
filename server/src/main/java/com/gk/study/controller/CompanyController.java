package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Company;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.CompanyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/company")
public class CompanyController {

    private final static Logger logger = LoggerFactory.getLogger(CompanyController.class);
    private static final List<String> ALLOWED_IMAGE_EXT =
            Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");

    @Autowired
    CompanyService service;

    @Value("${File.uploadPath}")
    private String uploadPath;

    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(){
        List<Company> list =  service.getCompanyList();

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Company company) throws IOException {
        if (company == null) {
            return new APIResponse(ResponeCode.FAIL, "企业参数不能为空");
        }
        if (!AuthContext.isPlatformAdmin()) {
            if (!service.getUserCompanyList(AuthContext.userId()).isEmpty()) {
                return new APIResponse(ResponeCode.FAIL, "当前账号已有企业资料，请直接编辑");
            }
            company.setUserId(AuthContext.userId());
        }
        saveCompany(company);

        service.createCompany(company);
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以删除企业");
        }
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的企业");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            if (id != null && id.trim().matches("\\d+")) {
                service.deleteCompany(id.trim());
            }
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Company company) throws IOException {
        if (company == null || company.getId() == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少企业标识");
        }
        Company existing = service.getCompanyById(String.valueOf(company.getId()));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "企业不存在");
        }
        if (!AuthContext.isPlatformAdmin()
                && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人所属企业");
        }
        company.setUserId(AuthContext.isPlatformAdmin() ? existing.getUserId() : AuthContext.userId());
        saveCompany(company);

        service.updateCompany(company);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    public void saveCompany(Company company) throws IOException {
        MultipartFile file = company.getCoverFile();
        String newFileName = null;
        if(file !=null && !file.isEmpty()) {

            // 存文件
            String oldFileName = file.getOriginalFilename();
            int dot = oldFileName == null ? -1 : oldFileName.lastIndexOf(".");
            if (dot <= 0) {
                logger.warn("拒绝没有扩展名的企业封面文件：{}", oldFileName);
                return;
            }
            String ext = oldFileName.substring(dot).toLowerCase();
            if (!ALLOWED_IMAGE_EXT.contains(ext)) {
                logger.warn("拒绝非法的企业封面文件后缀：{}", oldFileName);
                return;
            }
            String randomStr = UUID.randomUUID().toString();
            newFileName = randomStr + ext;
            String filePath = uploadPath + File.separator + "company" + File.separator + newFileName;
            File destFile = new File(filePath);
            if(!destFile.getParentFile().exists()){
                destFile.getParentFile().mkdirs();
            }
            file.transferTo(destFile);
        }
        if(!StringUtils.isEmpty(newFileName)) {
            company.cover = newFileName;
        }
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/listUserCompany", method = RequestMethod.GET)
    public APIResponse listUserCompany(String userId){
        String targetUserId = AuthContext.isPlatformAdmin() && !StringUtils.isEmpty(userId)
                ? userId.trim() : AuthContext.userId();
        if (StringUtils.isEmpty(targetUserId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        List<Company> list =  service.getUserCompanyList(targetUserId);

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }
}
