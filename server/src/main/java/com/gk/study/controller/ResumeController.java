package com.gk.study.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Resume;
import com.gk.study.entity.ResumeAttachment;
import com.gk.study.entity.ResumeSection;
import com.gk.study.entity.Message;
import com.gk.study.entity.Company;
import com.gk.study.entity.Conversation;
import com.gk.study.entity.Post;
import com.gk.study.mapper.ConversationMapper;
import com.gk.study.mapper.MessageMapper;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.CompanyService;
import com.gk.study.service.PostService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 在线简历接口。
 *
 * <p>除基础 CRUD 外，本类承担两件事：</p>
 * <ol>
 *   <li><b>简历附件落盘</b> —— 原实现只处理了头像（coverFile），
 *       简历附件使用独立记录，支持多份文件并按扩展名做白名单校验。</li>
 *   <li><b>按角色控制查看范围</b> —— 企业 HR 只能查看<b>投递过本企业岗位或与本企业 HR
 *       有过沟通</b>的候选人在线简历；附件简历不随在线简历返回，只有求职者在会话中
 *       主动分享后，对应 HR 才能通过受保护接口下载查看。</li>
 * </ol>
 */
@RestController
@RequestMapping("/resume")
public class ResumeController {

    private final static Logger logger = LoggerFactory.getLogger(ResumeController.class);

    /** 头像（coverFile）允许的图片格式 */
    private static final Set<String> IMAGE_EXT = new HashSet<>(Arrays.asList(
            ".png", ".jpg", ".jpeg", ".gif", ".webp"));

    /** 简历附件允许的格式：图片可直接预览，pdf/doc/docx 供下载查看 */
    private static final Set<String> FILE_EXT = new HashSet<>(Arrays.asList(
            ".png", ".jpg", ".jpeg", ".gif", ".webp", ".pdf", ".doc", ".docx"));

    /** 经历段落类型白名单 */
    private static final Set<String> SECTION_TYPES = new HashSet<>(Arrays.asList(
            ResumeSection.TYPE_WORK, ResumeSection.TYPE_PROJECT, ResumeSection.TYPE_EDU));

    @Autowired
    ResumeService service;

    @Autowired
    MessageMapper messageMapper;

    @Autowired
    ConversationMapper conversationMapper;

    @Autowired
    CompanyService companyService;

    @Autowired
    PostService postService;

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
     * 招聘方查看求职者的在线简历。
     *
     * <p>放行条件：当前登录账号是简历本人、平台管理员（后台管理用途），
     * 或者是<b>与该求职者存在招聘关系的企业 HR</b> —— 即求职者投递过本企业岗位，
     * 或与该 HR 有过站内沟通。HR 不能查看其他公司候选人的简历。
     * 附件简历不会随在线简历返回，只有求职者在会话中主动分享后，对应 HR
     * 才能通过受保护接口下载查看。</p>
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
        boolean isHr = AuthContext.role() == AuthContext.ROLE_HR;
        if (!isOwner && !isPlatformAdmin && !isHr) {
            logger.warn("越权查看简历被拒绝 operator={} resumeId={}", uid, resumeId);
            return new APIResponse(ResponeCode.FAIL, "无权查看该简历");
        }
        // HR 只能查看投递过本企业岗位、或与本企业 HR 沟通过的候选人
        if (isHr && !isOwner && !getHrCandidateUserIds(uid).contains(resume.getUserId())) {
            logger.warn("HR 越权查看非本企业候选人简历被拒绝 hr={} resumeId={} candidate={}",
                    uid, resumeId, resume.getUserId());
            return new APIResponse(ResponeCode.FAIL, "只能查看投递过本企业岗位或与本企业沟通过的候选人简历");
        }
        // 在线简历只展示正文。附件只在求职者主动发到聊天后开放给对应 HR。
        if (!isOwner && !isPlatformAdmin) {
            resume.setRaw("");
            resume.setAttachments(Collections.emptyList());
        }
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", resume);
    }

    /**
     * 企业 HR 的本企业人才库：只查询投递过本企业岗位、或与本企业 HR 有过沟通的候选人摘要。
     *
     * <p>只返回列表展示所需字段，不返回手机号、邮箱、附件等敏感信息；
     * 点击某个求职者后再通过 {@code /resume/view} 查看完整的在线简历正文。</p>
     */
    @Access(level = AccessLevel.ADMIN)
    @RequestMapping(value = "/talent/list", method = RequestMethod.GET)
    public APIResponse talentList(String keyword){
        if (AuthContext.role() != AuthContext.ROLE_HR) {
            return new APIResponse(ResponeCode.FAIL, "仅企业招聘账号可以访问本企业人才库");
        }
        Set<String> candidateIds = getHrCandidateUserIds(AuthContext.userId());
        List<Resume> list = service.getResumeList();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Resume resume : list) {
            // 只保留与本企业有招聘关系的候选人
            if (!candidateIds.contains(resume.getUserId())) {
                continue;
            }
            // 还没填写任何在线简历内容的求职者不进入人才库，避免出现空白卡片
            if (safe(resume.getName()).isEmpty()
                    && safe(resume.getAdvantage()).isEmpty()
                    && safe(resume.getExpectPosition()).isEmpty()) {
                continue;
            }
            if (!kw.isEmpty()) {
                String haystack = (safe(resume.getName()) + " "
                        + safe(resume.getExpectPosition()) + " "
                        + safe(resume.getExpectCity()) + " "
                        + safe(resume.getSkills()) + " "
                        + safe(resume.getSchool()) + " "
                        + safe(resume.getEducation())).toLowerCase();
                if (!haystack.contains(kw)) {
                    continue;
                }
            }
            Map<String, Object> item = new HashMap<>();
            item.put("id", resume.getId());
            item.put("userId", resume.getUserId());
            item.put("name", resume.getName());
            item.put("sex", resume.getSex());
            item.put("education", resume.getEducation());
            item.put("school", resume.getSchool());
            item.put("expectPosition", resume.getExpectPosition());
            item.put("expectCity", resume.getExpectCity());
            item.put("expectSalary", resume.getExpectSalary());
            item.put("workYears", resume.getWorkYears());
            item.put("skills", resume.getSkills());
            item.put("advantage", resume.getAdvantage());
            item.put("cover", resume.getCover());
            result.add(item);
        }
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", result);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    /**
     * 计算某位企业 HR 的候选人用户ID集合：
     * 投递过本企业岗位的求职者 + 与该 HR 有过站内会话的求职者。
     */
    private Set<String> getHrCandidateUserIds(String hrId) {
        Set<String> userIds = new HashSet<>();
        if (StringUtils.isEmpty(hrId)) {
            return userIds;
        }
        List<Company> companies = companyService.getUserCompanyList(hrId);
        for (Company company : companies) {
            if (company == null || company.getId() == null) {
                continue;
            }
            List<Post> posts = postService.getCompanyPost(String.valueOf(company.getId()));
            for (Post post : posts) {
                if (post != null && !StringUtils.isEmpty(post.getUserId())) {
                    userIds.add(post.getUserId());
                }
            }
        }
        List<Conversation> conversations = conversationMapper.selectMyConversations(hrId);
        for (Conversation conv : conversations) {
            if (conv != null && "hr".equals(conv.getMyRole()) && !StringUtils.isEmpty(conv.getPeerId())) {
                userIds.add(conv.getPeerId());
            }
        }
        return userIds;
    }

    /**
     * 下载简历附件。
     *
     * <p>附件不通过静态地址公开访问。HR 只有在求职者通过当前会话主动分享后，
     * 才能打开该条消息对应的文件副本。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/download", method = RequestMethod.GET)
    public ResponseEntity<?> download(String resumeId, String attachmentId, String conversationId) {
        String uid = AuthContext.userId();
        if (StringUtils.isEmpty(resumeId) || !resumeId.trim().matches("\\d+")) {
            return ResponseEntity.badRequest()
                    .body(new APIResponse(ResponeCode.FAIL, "简历标识不合法"));
        }

        Resume resume = service.getByIdWithSections(resumeId.trim());
        boolean isOwner = resume != null && uid != null && uid.equals(resume.getUserId());
        boolean isPlatformAdmin = AuthContext.isPlatformAdmin();
        ResumeAttachment attachment = null;
        String rawName;
        String downloadName;
        if (!isOwner && !isPlatformAdmin) {
            if (StringUtils.isEmpty(attachmentId) || !attachmentId.trim().matches("\\d+")
                    || StringUtils.isEmpty(conversationId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new APIResponse(ResponeCode.FAIL, "该附件需要由求职者在会话中分享后才能查看"));
            }
            Message shared = messageMapper.findSharedResumeAttachment(conversationId.trim(), resumeId.trim(),
                    attachmentId.trim(), uid);
            if (shared == null || StringUtils.isEmpty(shared.getAttachmentStoredName())) {
                logger.warn("未找到该 HR 可访问的简历附件分享 operator={} resumeId={} attachmentId={} conversationId={}",
                        uid, resumeId, attachmentId, conversationId);
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new APIResponse(ResponeCode.FAIL, "该附件尚未分享给你"));
            }
            rawName = shared.getAttachmentStoredName();
            downloadName = safeOriginalName(shared.getAttachmentName(), rawName);
        } else {
            if (resume == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new APIResponse(ResponeCode.FAIL, "简历不存在"));
            }
            if (!StringUtils.isEmpty(attachmentId)) {
                if (!attachmentId.trim().matches("\\d+")) {
                    return ResponseEntity.badRequest()
                            .body(new APIResponse(ResponeCode.FAIL, "附件标识不合法"));
                }
                if ("0".equals(attachmentId.trim())) {
                    // Synthetic ID used for legacy b_resume.raw values before migration.
                    List<ResumeAttachment> attachments = service.getAttachments(resumeId.trim(), resume.getRaw());
                    attachment = attachments.stream().filter(item -> item.getId() == 0L).findFirst().orElse(null);
                } else {
                    attachment = service.getAttachment(attachmentId.trim(), resumeId.trim());
                }
            } else {
                List<ResumeAttachment> attachments = service.getAttachments(resumeId.trim(), resume.getRaw());
                if (!attachments.isEmpty()) {
                    attachment = attachments.get(0);
                }
            }
            if (attachment == null || StringUtils.isEmpty(attachment.getStoredName())) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new APIResponse(ResponeCode.FAIL, "该简历没有上传附件"));
            }
            rawName = attachment.getStoredName();
            downloadName = safeOriginalName(attachment.getOriginalName(), rawName);
        }

        File resumeDir = new File(uploadPath, isOwner || isPlatformAdmin ? "resume" : "resume-share");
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
            MediaType mediaType = MediaTypeFactory.getMediaType(downloadName)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM);
            boolean inline = mediaType.equals(MediaType.APPLICATION_PDF)
                    || mediaType.getType().equalsIgnoreCase("image");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(mediaType);
            headers.setContentLength(file.length());
            headers.setContentDisposition(ContentDisposition.builder(inline ? "inline" : "attachment")
                    .filename(downloadName, StandardCharsets.UTF_8)
                    .build());
            logger.info("简历附件下载成功 operator={} resumeId={} attachmentId={} shared={}",
                    uid, resumeId, attachmentId, !isOwner && !isPlatformAdmin);
            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (IOException e) {
            logger.error("读取简历附件失败 operator={} resumeId={} raw={}", uid, resumeId, rawName, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new APIResponse(ResponeCode.INTERNAL_SERVER_ERROR, "读取简历附件失败"));
        }
    }

    /** Remove one of the current user's attachments. */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/attachment/delete", method = RequestMethod.POST)
    @Transactional
    public APIResponse deleteAttachment(String resumeId, String attachmentId) {
        if (StringUtils.isEmpty(resumeId) || StringUtils.isEmpty(attachmentId)
                || !resumeId.trim().matches("\\d+") || !attachmentId.trim().matches("\\d+")) {
            return new APIResponse(ResponeCode.FAIL, "附件参数不合法");
        }
        Resume resume = service.getByIdWithSections(resumeId.trim());
        if (resume == null) {
            return new APIResponse(ResponeCode.FAIL, "简历不存在");
        }
        if (!AuthContext.isPlatformAdmin() && !AuthContext.userId().equals(resume.getUserId())) {
            return new APIResponse(ResponeCode.FAIL, "只能修改本人的简历");
        }
        ResumeAttachment attachment;
        if ("0".equals(attachmentId.trim())) {
            if (StringUtils.isEmpty(resume.getRaw())) {
                return new APIResponse(ResponeCode.FAIL, "附件不存在");
            }
            attachment = new ResumeAttachment();
            attachment.setId(0L);
            attachment.setStoredName(resume.getRaw());
        } else {
            attachment = service.getAttachment(attachmentId.trim(), resumeId.trim());
            if (attachment == null) {
                return new APIResponse(ResponeCode.FAIL, "附件不存在");
            }
            service.deleteAttachment(attachmentId.trim(), resumeId.trim());
        }
        deleteStoredAttachment(attachment.getStoredName());
        if (attachment.getId() == 0L) {
            resume.setRaw("");
            service.updateResume(resume);
        } else {
            if (attachment.getStoredName().equals(resume.getRaw())) {
                resume.setRaw("");
                service.updateResume(resume);
            }
        }
        logger.info("简历附件删除 operator={} resumeId={} attachmentId={}",
                AuthContext.userId(), resumeId, attachmentId);
        return new APIResponse(ResponeCode.SUCCESS, "附件已删除");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Resume resume, String sectionsJson,
                              @RequestParam(value = "rawFiles", required = false) List<MultipartFile> rawFiles) throws IOException {
        if (service.getDetail(AuthContext.userId()) != null) {
            return new APIResponse(ResponeCode.FAIL, "已有简历，请直接编辑");
        }
        List<ResumeSection> sections;
        try {
            sections = parseSections(sectionsJson);
        } catch (IllegalArgumentException e) {
            return new APIResponse(ResponeCode.FAIL, e.getMessage());
        }
        String coverErr = checkCoverFile(resume.getCoverFile());
        if (coverErr != null) {
            return new APIResponse(ResponeCode.FAIL, coverErr);
        }
        List<MultipartFile> incomingFiles = resumeFiles(resume, rawFiles);
        String err = checkRawFiles(incomingFiles, 0);
        if (err != null) {
            return new APIResponse(ResponeCode.FAIL, err);
        }
        // 简历归属固定取登录态：否则表单里换一个 user_id 就能给他人建简历
        resume.setUserId(AuthContext.userId());
        saveResume(resume);
        service.createResume(resume);
        List<ResumeAttachment> newAttachments = storeResumeAttachments(incomingFiles, 0);
        if (!newAttachments.isEmpty()) {
            resume.setRaw(newAttachments.get(0).getStoredName());
            service.updateResume(resume);
        }
        service.saveAttachments(String.valueOf(resume.getId()), newAttachments);
        service.saveSections(String.valueOf(resume.getId()), sections);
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
    public APIResponse update(Resume resume, String sectionsJson,
                              @RequestParam(value = "rawFiles", required = false) List<MultipartFile> rawFiles) throws IOException {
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
        List<ResumeSection> sections = null;
        if (!StringUtils.isEmpty(sectionsJson)) {
            try {
                sections = parseSections(sectionsJson);
            } catch (IllegalArgumentException e) {
                return new APIResponse(ResponeCode.FAIL, e.getMessage());
            }
        }
        String coverErr = checkCoverFile(resume.getCoverFile());
        if (coverErr != null) {
            return new APIResponse(ResponeCode.FAIL, coverErr);
        }
        List<MultipartFile> incomingFiles = resumeFiles(resume, rawFiles);
        List<ResumeAttachment> existingAttachments = service.getAttachments(
                String.valueOf(existing.getId()), existing.getRaw());
        String err = checkRawFiles(incomingFiles, existingAttachments.size());
        if (err != null) {
            return new APIResponse(ResponeCode.FAIL, err);
        }
        saveResume(resume);
        List<ResumeAttachment> newAttachments =
                storeResumeAttachments(incomingFiles, existingAttachments.size());
        if (StringUtils.isEmpty(existing.getRaw()) && !newAttachments.isEmpty()) {
            resume.setRaw(newAttachments.get(0).getStoredName());
        } else {
            resume.setRaw(existing.getRaw());
        }
        service.updateResume(resume);
        service.saveAttachments(String.valueOf(resume.getId()), newAttachments);
        // 后台旧版编辑表单不提交 sectionsJson，缺省时保留已有经历；
        // 前台表单即使要清空经历也会提交 "[]"，仍然会进入覆盖保存。
        if (sections != null) {
            service.saveSections(String.valueOf(resume.getId()), sections);
        }
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    /**
     * 保存上传头像。简历附件由附件表单独保存，支持一份简历最多三份。
     *
     * <p>头像落盘到 {@code ${File.uploadPath}/resume-cover/}。附件落盘到
     * {@code ${File.uploadPath}/resume/}。附件目录不公开映射，前端统一调用
     * {@code /resume/download} 并经过权限校验。</p>
     */
    public void saveResume(Resume resume) throws IOException {
        String coverName = saveFile(resume.getCoverFile(), IMAGE_EXT, "resume-cover");
        if (!StringUtils.isEmpty(coverName)) {
            resume.cover = coverName;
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

    private List<MultipartFile> resumeFiles(Resume resume, List<MultipartFile> rawFiles) {
        List<MultipartFile> files = new ArrayList<>();
        if (resume.getRawFile() != null && !resume.getRawFile().isEmpty()) {
            files.add(resume.getRawFile());
        }
        if (rawFiles != null) {
            for (MultipartFile file : rawFiles) {
                if (file != null && !file.isEmpty()) {
                    files.add(file);
                }
            }
        }
        return files;
    }

    private String checkRawFiles(List<MultipartFile> files, int existingCount) {
        if (existingCount + files.size() > 3) {
            return "每份简历最多上传 3 份附件，请先删除已有附件";
        }
        for (MultipartFile file : files) {
            if (!FILE_EXT.contains(extensionOf(file.getOriginalFilename()))) {
                return "简历附件仅支持 PDF、DOC、DOCX 或图片格式";
            }
        }
        return null;
    }

    private List<ResumeAttachment> storeResumeAttachments(List<MultipartFile> files, int startSortNo) throws IOException {
        List<ResumeAttachment> attachments = new ArrayList<>();
        for (MultipartFile file : files) {
            String storedName = saveFile(file, FILE_EXT, "resume");
            ResumeAttachment attachment = new ResumeAttachment();
            attachment.setStoredName(storedName);
            attachment.setOriginalName(safeOriginalName(file.getOriginalFilename(), storedName));
            attachment.setSortNo(startSortNo + attachments.size());
            attachments.add(attachment);
        }
        return attachments;
    }

    private String safeOriginalName(String originalName, String fallback) {
        String name = StringUtils.isEmpty(originalName) ? fallback : originalName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\p{Cntrl}]", "_").trim();
        if (name.codePointCount(0, name.length()) > 255) {
            name = name.substring(0, name.offsetByCodePoints(0, 255));
        }
        return StringUtils.isEmpty(name) ? fallback : name;
    }

    private void deleteStoredAttachment(String storedName) {
        if (StringUtils.isEmpty(storedName)) {
            return;
        }
        File resumeDir = new File(uploadPath, "resume");
        try {
            File file = new File(resumeDir, storedName);
            String basePath = resumeDir.getCanonicalPath() + File.separator;
            if (file.getCanonicalPath().startsWith(basePath) && file.isFile() && !file.delete()) {
                logger.warn("删除简历附件文件失败 raw={}", storedName);
            }
        } catch (IOException e) {
            logger.warn("删除简历附件文件失败 raw={}", storedName, e);
        }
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
            if (sections == null) {
                throw new IllegalArgumentException("简历经历必须是数组");
            }
            for (ResumeSection section : sections) {
                if (section == null) {
                    continue;
                }
                String type = section.getType() == null ? "" : section.getType().toUpperCase();
                section.setType(SECTION_TYPES.contains(type) ? type : ResumeSection.TYPE_PROJECT);
            }
            return sections;
        } catch (Exception e) {
            logger.warn("简历经历段落解析失败，本次保存已拒绝：{}", e.getMessage());
            throw new IllegalArgumentException("简历经历格式不正确，请刷新后重试", e);
        }
    }
}
