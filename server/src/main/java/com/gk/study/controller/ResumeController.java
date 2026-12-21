package com.gk.study.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Resume;
import com.gk.study.entity.ResumeSection;
import com.gk.study.mapper.PostMapper;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ResumeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 在线简历接口。
 *
 * <p>除基础 CRUD 外，本类承担两件事：</p>
 * <ol>
 *   <li><b>简历附件落盘</b> —— 原实现只处理了头像（coverFile），
 *       {@code rawFile} 被完全忽略，导致"求职者上传简历附件"永远不生效、
 *       HR 那边点开的永远是空。这里补上，并按扩展名做白名单校验。</li>
 *   <li><b>按角色控制查看范围</b> —— 简历里有手机号与邮箱，
 *       因此「HR 查看投递者在线简历」必须校验"这份简历是否投递到我发布的岗位"，
 *       不能只凭一个 resumeId 就返回全站任意简历。</li>
 * </ol>
 */
@RestController
@RequestMapping("/resume")
public class ResumeController {

    private final static Logger logger = LoggerFactory.getLogger(ResumeController.class);

    /** 头像（coverFile）允许的图片格式 */
    private static final Set<String> IMAGE_EXT = new HashSet<>(Arrays.asList(
            ".png", ".jpg", ".jpeg", ".gif", ".webp"));

    /** 简历附件（rawFile）允许的格式：图片可直接预览，pdf/doc/docx 供下载查看 */
    private static final Set<String> FILE_EXT = new HashSet<>(Arrays.asList(
            ".png", ".jpg", ".jpeg", ".gif", ".webp", ".pdf", ".doc", ".docx"));

    /** 经历段落类型白名单 */
    private static final Set<String> SECTION_TYPES = new HashSet<>(Arrays.asList(
            ResumeSection.TYPE_WORK, ResumeSection.TYPE_PROJECT, ResumeSection.TYPE_EDU));

    @Autowired
    ResumeService service;

    @Autowired
    PostMapper postMapper;

    @Autowired
    ObjectMapper objectMapper;

    @Value("${File.uploadPath}")
    private String uploadPath;

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(){
        // 简历包含手机号、邮箱和附件文件名，只允许平台管理员查看全量数据。
        // 企业 HR 查看候选人简历走 /view，那里会按投递关系逐条校验。
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "无权查看全部简历");
        }
        List<Resume> list =  service.getResumeList();

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 我的简历详情（含工作/项目/教育经历段落）。
     *
     * <p>加了登录校验：简历里有手机号与邮箱，不该允许匿名拉取。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/detail", method = RequestMethod.GET)
    public APIResponse detail(String userId){
        // 普通登录用户只能查询自己的简历；只有平台管理员可以按 userId 代查。
        String targetUserId = AuthContext.isPlatformAdmin() && !StringUtils.isEmpty(userId)
                ? userId.trim() : AuthContext.userId();
        if (StringUtils.isEmpty(targetUserId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        Resume resume =  service.getDetail(targetUserId);

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", resume);
    }

    /**
     * HR 查看投递者的在线简历。
     *
     * <p>放行条件：当前登录账号是简历本人，<b>或者</b>这份简历确实投递过
     * 当前账号发布的岗位。后者同时覆盖了"企业账号 ↔ 公司"一对一的前提，
     * 因此无需再引入公司维度判断。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/view", method = RequestMethod.GET)
    public APIResponse view(String resumeId){
        String uid = AuthContext.userId();
        if (StringUtils.isEmpty(resumeId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少简历参数");
        }
        Resume resume = service.getByIdWithSections(resumeId);
        if (resume == null) {
            return new APIResponse(ResponeCode.FAIL, "简历不存在");
        }
        boolean isOwner = uid != null && uid.equals(resume.getUserId());
        boolean isPlatformAdmin = AuthContext.isPlatformAdmin();
        if (!isOwner && !isPlatformAdmin && postMapper.countResumeDeliveredToHr(resumeId, uid) <= 0) {
            logger.warn("越权查看简历被拒绝 operator={} resumeId={}", uid, resumeId);
            return new APIResponse(ResponeCode.FAIL, "无权查看该简历");
        }
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", resume);
    }

    /**
     * 下载简历附件。
     *
     * <p>附件不再通过 /staticfiles/resume/** 公开访问。下载人必须是简历本人、
     * 平台管理员，或者确实收到过该简历投递的 HR。这样即使别人猜到文件名，
     * 也无法绕过登录和投递关系直接拿到附件。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/download", method = RequestMethod.GET)
    public ResponseEntity<?> download(String resumeId) {
        String uid = AuthContext.userId();
        if (StringUtils.isEmpty(resumeId) || !resumeId.trim().matches("\\d+")) {
            return ResponseEntity.badRequest()
                    .body(new APIResponse(ResponeCode.FAIL, "简历标识不合法"));
        }

        Resume resume = service.getByIdWithSections(resumeId.trim());
        if (resume == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new APIResponse(ResponeCode.FAIL, "简历不存在"));
        }

        boolean isOwner = uid != null && uid.equals(resume.getUserId());
        boolean isPlatformAdmin = AuthContext.isPlatformAdmin();
        boolean isDeliveredToHr = !isOwner && !isPlatformAdmin && uid != null
                && postMapper.countResumeDeliveredToHr(resumeId.trim(), uid) > 0;
        if (!isOwner && !isPlatformAdmin && !isDeliveredToHr) {
            logger.warn("越权下载简历附件被拒绝 operator={} resumeId={}", uid, resumeId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new APIResponse(ResponeCode.FAIL, "无权下载该简历附件"));
        }

        String rawName = resume.getRaw();
        if (StringUtils.isEmpty(rawName)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new APIResponse(ResponeCode.FAIL, "该简历没有上传附件"));
        }

        File resumeDir = new File(uploadPath, "resume");
        try {
            File file = new File(resumeDir, rawName);
            String basePath = resumeDir.getCanonicalPath() + File.separator;
            String filePath = file.getCanonicalPath();
            if (!filePath.startsWith(basePath) || !file.isFile()) {
                logger.warn("简历附件文件不存在或路径非法 resumeId={} raw={}", resumeId, rawName);
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new APIResponse(ResponeCode.FAIL, "简历附件不存在"));
            }

            Resource resource = new FileSystemResource(file);
            MediaType mediaType = MediaTypeFactory.getMediaType(rawName)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM);
            boolean inline = mediaType.equals(MediaType.APPLICATION_PDF)
                    || mediaType.getType().equalsIgnoreCase("image");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(mediaType);
            headers.setContentLength(file.length());
            headers.setContentDisposition(ContentDisposition.builder(inline ? "inline" : "attachment")
                    .filename(rawName, StandardCharsets.UTF_8)
                    .build());
            logger.info("简历附件下载成功 operator={} resumeId={} raw={}", uid, resumeId, rawName);
            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (IOException e) {
            logger.error("读取简历附件失败 operator={} resumeId={} raw={}", uid, resumeId, rawName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new APIResponse(ResponeCode.INTERNAL_SERVER_ERROR, "读取简历附件失败"));
        }
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Resume resume, String sectionsJson) throws IOException {
        if (service.getDetail(AuthContext.userId()) != null) {
            return new APIResponse(ResponeCode.FAIL, "已有简历，请直接编辑");
        }
        String coverErr = checkCoverFile(resume.getCoverFile());
        if (coverErr != null) {
            return new APIResponse(ResponeCode.FAIL, coverErr);
        }
        String err = checkRawFile(resume.getRawFile());
        if (err != null) {
            return new APIResponse(ResponeCode.FAIL, err);
        }
        // 简历归属固定取登录态：否则表单里换一个 user_id 就能给他人建简历
        resume.setUserId(AuthContext.userId());
        saveResume(resume);
        service.createResume(resume);
        service.saveSections(String.valueOf(resume.getId()), parseSections(sectionsJson));
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以删除简历");
        }
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的简历");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            if (!StringUtils.isEmpty(id) && !id.trim().isEmpty()) {
                service.deleteResume(id.trim());
            }
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Resume resume, String sectionsJson) throws IOException {
        if (resume == null || resume.getId() == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少简历标识");
        }
        // 普通用户只能改自己的简历；平台管理员可以在后台编辑候选人简历，
        // 但必须保留原归属，不能因为后台表单没有 userId 就把简历转给管理员。
        Resume existing = service.getByIdWithSections(String.valueOf(resume.getId()));
        if (existing == null) {
            return new APIResponse(ResponeCode.FAIL, "简历不存在");
        }
        if (!AuthContext.isPlatformAdmin()
                && !AuthContext.userId().equals(existing.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的简历");
        }
        resume.setUserId(existing.getUserId());
        String coverErr = checkCoverFile(resume.getCoverFile());
        if (coverErr != null) {
            return new APIResponse(ResponeCode.FAIL, coverErr);
        }
        String err = checkRawFile(resume.getRawFile());
        if (err != null) {
            return new APIResponse(ResponeCode.FAIL, err);
        }
        saveResume(resume);
        service.updateResume(resume);
        // 后台旧版编辑表单不提交 sectionsJson，缺省时保留已有经历；
        // 前台表单即使要清空经历也会提交 "[]"，仍然会进入覆盖保存。
        if (!StringUtils.isEmpty(sectionsJson)) {
            service.saveSections(String.valueOf(resume.getId()), parseSections(sectionsJson));
        }
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    /**
     * 保存上传文件：头像与简历附件。
     *
     * <p>头像落盘到 {@code ${File.uploadPath}/resume-cover/}，简历附件落盘到
     * {@code ${File.uploadPath}/resume/}。附件目录不公开映射，前端统一调用
     * {@code /resume/download} 并经过权限校验。</p>
     */
    public void saveResume(Resume resume) throws IOException {
        String coverName = saveFile(resume.getCoverFile(), IMAGE_EXT, "resume-cover");
        if (!StringUtils.isEmpty(coverName)) {
            resume.cover = coverName;
        }
        // 简历附件：原实现漏掉了这段，是"附件点不开"的根因
        String rawName = saveFile(resume.getRawFile(), FILE_EXT, "resume");
        if (!StringUtils.isEmpty(rawName)) {
            resume.raw = rawName;
        }
    }

    /** 把上传文件存到 uploadPath/resume/ 下，返回新的文件名；空文件返回 null */
    private String saveFile(MultipartFile file, Set<String> allowedExt, String folder) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }
        String ext = extensionOf(file.getOriginalFilename());
        if (!allowedExt.contains(ext)) {
            throw new IOException("不支持的文件格式：" + ext);
        }
        String newFileName = UUID.randomUUID().toString() + ext;
        File destFile = new File(uploadPath + File.separator + folder + File.separator + newFileName);
        if (!destFile.getParentFile().exists()) {
            destFile.getParentFile().mkdirs();
        }
        file.transferTo(destFile);
        return newFileName;
    }

    /**
     * 校验简历附件格式。
     *
     * <p>提前校验是为了给用户一句人话提示；真正落盘时 saveFile 还会再挡一次，
     * 避免绕过前端直接调接口的情况。</p>
     */
    private String checkRawFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (!FILE_EXT.contains(extensionOf(file.getOriginalFilename()))) {
            return "简历附件仅支持 pdf / doc / docx / 图片格式";
        }
        return null;
    }

    private String checkCoverFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (!IMAGE_EXT.contains(extensionOf(file.getOriginalFilename()))) {
            return "头像仅支持 png / jpg / jpeg / gif / webp 格式";
        }
        return null;
    }

    private String extensionOf(String fileName) {
        if (fileName == null || fileName.lastIndexOf(".") < 0) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf(".")).toLowerCase();
    }

    /**
     * 解析前端随表单一起提交的经历段落 JSON。
     *
     * <p>简历表单是 multipart（要带文件），没法直接绑定 List，所以前端把段落
     * 序列化成一个 JSON 字符串字段 {code sectionsJson} 提交，这里反序列化。
     * 解析失败只记日志、返回空列表，不影响简历主体保存。</p>
     */
    private List<ResumeSection> parseSections(String sectionsJson) {
        if (StringUtils.isEmpty(sectionsJson)) {
            return new ArrayList<>();
        }
        try {
            List<ResumeSection> sections = objectMapper.readValue(
                    sectionsJson, new TypeReference<List<ResumeSection>>() {
                    });
            for (ResumeSection section : sections) {
                if (section == null) {
                    continue;
                }
                String type = section.getType() == null ? "" : section.getType().toUpperCase();
                section.setType(SECTION_TYPES.contains(type) ? type : ResumeSection.TYPE_PROJECT);
            }
            return sections;
        } catch (Exception e) {
            logger.warn("简历经历段落解析失败，已忽略：{}", e.getMessage());
            return new ArrayList<>();
        }
    }
}
