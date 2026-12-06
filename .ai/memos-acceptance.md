# Memos 局域网验收环境

测试实例使用 Memos 26.11.3，设备或模拟器需要能访问该实例所在的局域网。[打开测试实例](http://192.168.31.209:5230/)

## 恢复本地配置

将下面的模板保存到仓库内的 `.ai/memos-acceptance.local.env`，把 `MEMOS_PASSWORD` 填为 `test` 测试账号的当前密码。这个本地文件已被 Git 忽略。

```dotenv
MEMOS_SERVER_URL=http://192.168.31.209:5230/
MEMOS_USERNAME=test
MEMOS_PASSWORD=
```

## 登录验收

1. 在 Memao 连接页选择「用户名和密码」，填写测试实例地址和账号。
2. 如果系统请求局域网权限，选择允许。成功进入笔记页即通过。
3. 验证会话续期时，强制停止并重新打开应用，确认无需再次输入密码且同步成功。
