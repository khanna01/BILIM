package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.ResetPasswordRequest;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.mail.Mail;
import com.ssafy.bilim.global.mail.MailSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

// 비밀번호 찾기: 재설정 링크를 메일로 보내고, 링크의 토큰으로 새 비밀번호를 정한다.
@Slf4j
@Service
public class PasswordResetService {

    private final PasswordResetTokenService tokenService;
    private final MailSender mailSender;
    private final TaskExecutor taskExecutor;
    private final String webBaseUrl;
    private final String resetMailTemplate;

    public PasswordResetService(PasswordResetTokenService tokenService, MailSender mailSender,
                                @Qualifier("applicationTaskExecutor") TaskExecutor taskExecutor,
                                @Value("${bilim.web.base-url}") String webBaseUrl) throws IOException {
        this.resetMailTemplate = new ClassPathResource("mail/password-reset.html")
                .getContentAsString(StandardCharsets.UTF_8);
        this.tokenService = tokenService;
        this.mailSender = mailSender;
        this.taskExecutor = taskExecutor;
        this.webBaseUrl = webBaseUrl.strip().replaceAll("/+$", "");
    }

    // 여기서 알려 주는 오류 두 가지는 이메일과 관계없이 모두에게 같다. 가입 여부에 따라 다른 답을 하지 않는다.
    public void requestMail(String email) {
        if (!mailSender.isConfigured() || webBaseUrl.isBlank()) {
            throw new BusinessException(ErrorCode.MAIL_NOT_CONFIGURED);
        }
        if (tokenService.isDailyLimitReached()) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_CLOSED);
        }
        // 회원을 찾고 메일을 보내는 일은 응답한 뒤에 한다. 응답이 걸린 시간으로도 가입 여부를 알 수 없다.
        try {
            taskExecutor.execute(() -> issueAndSend(email));
        } catch (TaskRejectedException e) {
            // 요청이 한꺼번에 몰려 기다리는 자리(application.properties)가 다 찼다.
            throw new BusinessException(ErrorCode.PASSWORD_RESET_CLOSED);
        }
    }

    public void resetPassword(ResetPasswordRequest request) {
        tokenService.resetPassword(request.token(), request.newPassword());
    }

    private void issueAndSend(String email) {
        try {
            // 토큰 저장이 커밋된 뒤에 메일을 보낸다. 메일 서버를 기다리는 동안 DB 연결을 붙잡지 않는다.
            String token = tokenService.issue(email);
            if (token != null) {
                mailSender.send(resetMail(email, token));
            }
        } catch (RuntimeException e) {
            // 이메일 주소와 토큰은 기록하지 않는다.
            log.warn("비밀번호 재설정 메일을 보내지 못함: {}",
                    e instanceof IllegalStateException ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    // 주소의 # 뒤는 브라우저가 서버로 보내지 않으므로 토큰이 접속 기록에 남지 않는다.
    private Mail resetMail(String email, String token) {
        String link = webBaseUrl + "/reset-password#token=" + token;
        long minutes = PasswordResetTokenService.VALID_TIME.toMinutes();
        String html = resetMailTemplate
                .replace("{{minutes}}", Long.toString(minutes))
                .replace("{{resetLink}}", HtmlUtils.htmlEscape(link, StandardCharsets.UTF_8.name()));
        String text = """
                빌림 비밀번호를 다시 정하려면 아래 주소를 열어 주세요.
                %s

                링크는 %d분 동안 한 번만 쓸 수 있습니다.
                요청하지 않았다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않습니다.
                """.formatted(link, minutes);
        return new Mail(email, "[빌림] 비밀번호 재설정 안내", html, text);
    }
}
