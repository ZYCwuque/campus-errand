package com.example.campuserrand.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.dto.RechargeRequest;
import com.example.campuserrand.dto.UserProfileUpdateRequest;
import com.example.campuserrand.dto.WithdrawRequest;
import com.example.campuserrand.entity.CreditScoreLog;
import com.example.campuserrand.entity.SysUser;
import com.example.campuserrand.entity.WalletTransaction;
import com.example.campuserrand.mapper.CreditScoreLogMapper;
import com.example.campuserrand.mapper.SysUserMapper;
import com.example.campuserrand.mapper.WalletTransactionMapper;
import com.example.campuserrand.security.CurrentUserContext;
import com.example.campuserrand.service.OperationLogService;
import com.example.campuserrand.util.SensitiveDataMaskUtil;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户个人中心与钱包控制器。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private final SysUserMapper userMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final CreditScoreLogMapper creditScoreLogMapper;
    private final OperationLogService operationLogService;

    public UserController(SysUserMapper userMapper,
                          WalletTransactionMapper walletTransactionMapper,
                          CreditScoreLogMapper creditScoreLogMapper,
                          OperationLogService operationLogService) {
        this.userMapper = userMapper;
        this.walletTransactionMapper = walletTransactionMapper;
        this.creditScoreLogMapper = creditScoreLogMapper;
        this.operationLogService = operationLogService;
    }

    @GetMapping("/{id}")
    public ApiResponse<SysUser> detail(@PathVariable Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        SysUser current = userMapper.selectById(currentUserId);
        boolean canViewFull = current != null && (current.getId().equals(id) || "ADMIN".equals(current.getRole()));
        if (!canViewFull) {
            user.setPhone(SensitiveDataMaskUtil.maskPhone(user.getPhone()));
            user.setStudentNo(SensitiveDataMaskUtil.maskStudentNo(user.getStudentNo()));
        }
        user.setPassword(null);
        return ApiResponse.ok(user);
    }

    @PutMapping("/{id}/profile")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<SysUser> updateProfile(@PathVariable Long id, @Valid @RequestBody UserProfileUpdateRequest request) {
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        SysUser current = userMapper.selectById(currentUserId);
        if (current == null || (!currentUserId.equals(id) && !"ADMIN".equals(current.getRole()))) {
            throw new BusinessException("无权修改该用户信息");
        }
        SysUser user = userMapper.selectForUpdate(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setNickname(request.getNickname());
        user.setPhone(request.getPhone());
        user.setStudentNo(request.getStudentNo());
        userMapper.updateById(user);
        user.setPassword(null);
        return ApiResponse.ok(user);
    }

    @PostMapping("/{id}/recharge")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<SysUser> recharge(@PathVariable Long id, @Validated @RequestBody RechargeRequest request) {
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        if (!currentUserId.equals(id)) {
            throw new BusinessException("只允许给当前登录账户充值");
        }
        SysUser user = userMapper.selectForUpdate(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        BigDecimal balance = nullToZero(user.getWalletBalance()).add(request.getAmount());
        user.setWalletBalance(balance);
        userMapper.updateById(user);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUserId(id);
        transaction.setType("RECHARGE");
        transaction.setAmount(request.getAmount());
        transaction.setBalanceAfter(user.getWalletBalance());
        transaction.setRemark("用户充值");
        walletTransactionMapper.insert(transaction);
        operationLogService.log(id, "USER_RECHARGE", "USER", id, "用户充值 " + request.getAmount() + " 元");
        user.setPassword(null);
        return ApiResponse.ok(user);
    }

    @PostMapping("/{id}/withdraw")
    @Transactional(rollbackFor = Exception.class)
    public ApiResponse<SysUser> withdraw(@PathVariable Long id, @Validated @RequestBody WithdrawRequest request) {
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        if (!currentUserId.equals(id)) {
            throw new BusinessException("只允许当前登录账户提现");
        }
        SysUser user = userMapper.selectForUpdate(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        BigDecimal balance = nullToZero(user.getWalletBalance());
        if (balance.compareTo(request.getAmount()) < 0) {
            throw new BusinessException("可提现余额不足");
        }
        user.setWalletBalance(balance.subtract(request.getAmount()));
        userMapper.updateById(user);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setUserId(id);
        transaction.setType("WITHDRAW");
        transaction.setAmount(request.getAmount().negate());
        transaction.setBalanceAfter(user.getWalletBalance());
        transaction.setRemark("用户提现");
        walletTransactionMapper.insert(transaction);
        operationLogService.log(id, "USER_WITHDRAW", "USER", id, "用户提现 " + request.getAmount() + " 元");
        user.setPassword(null);
        return ApiResponse.ok(user);
    }

    @GetMapping("/{id}/wallet-transactions")
    public ApiResponse<List<WalletTransaction>> walletTransactions(@PathVariable Long id) {
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        if (!currentUserId.equals(id)) {
            throw new BusinessException("无权查看该用户钱包流水");
        }
        List<WalletTransaction> records = walletTransactionMapper.selectList(
                new LambdaQueryWrapper<WalletTransaction>()
                        .eq(WalletTransaction::getUserId, id)
                        .orderByDesc(WalletTransaction::getCreateTime)
        );
        return ApiResponse.ok(records);
    }

    @GetMapping("/{id}/credit-score-logs")
    public ApiResponse<List<CreditScoreLog>> creditScoreLogs(@PathVariable Long id) {
        Long currentUserId = CurrentUserContext.requireCurrentUserId();
        if (!currentUserId.equals(id)) {
            throw new BusinessException("无权查看该用户信用分记录");
        }
        List<CreditScoreLog> records = creditScoreLogMapper.selectList(
                new LambdaQueryWrapper<CreditScoreLog>()
                        .eq(CreditScoreLog::getUserId, id)
                        .orderByDesc(CreditScoreLog::getCreateTime)
        );
        return ApiResponse.ok(records);
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
