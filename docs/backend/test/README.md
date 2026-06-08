# 后端模块测试

> 本项目后端模块的自动化测试框架、测试脚本与测试报告汇总目录。

---

## 📂 目录结构

```
docs/backend/test/
├── README.md                          # 本文件 — 测试目录总览
├── Auth模块测试报告.md                 # Auth 模块测试报告
├── Product模块测试报告.md              # Product 模块测试报告
├── Order模块测试报告.md                # Order 模块测试报告
└── assets/
    ├── test-scripts/                  # 测试脚本
    │   ├── auth_ps1/                  #   Auth 模块 PowerShell 测试脚本
    │   ├── product_python/            #   Product 模块 Python 测试框架
    │   └── order_python/              #   Order 模块 Python 测试框架
    └── test-results/                  # 测试结果（JSON 数据）
        ├── auth/                      #   Auth 模块测试结果
        ├── product/                   #   Product 模块测试结果
        └── order/                     #   Order 模块测试结果
```

---

## 📊 测试总览

| 模块 | 测试脚本语言 | 测试用例数 | 通过率 | 最新测试时间 |
|:----:|:----------:|:---------:|:-----:|:----------:|
| **Auth** | PowerShell | **53** | **100%** | 2026-06-07 |
| **Product** | Python | **121** | **100%** | 2026-06-07 |
| **Order** | Python | **121** | **100%** | 2026-06-08 |
| **合计** | — | **295** | **100%** | — |

---

## 🚀 快速运行

### Auth 模块（PowerShell）

```powershell
cd assets\test-scripts\auth_ps1
.\run_all_tests.ps1
```

### Product 模块（Python）

```bash
cd assets\test-scripts\product_python

# 创建虚拟环境（首次运行）
python -m venv venv
venv\Scripts\activate
pip install -r requirements.txt

# 运行测试
python run_all_tests.py

# 跳过环境管理（后端已在运行）
python run_all_tests.py --skip-env
```

### Order 模块（Python）

```bash
cd assets\test-scripts\order_python

# 创建虚拟环境（首次运行）
python -m venv venv
venv\Scripts\activate
pip install -r requirements.txt

# 运行测试
python run_all_tests.py

# 跳过环境管理（后端已在运行）
python run_all_tests.py --skip-env
```

---

## 📋 测试模块说明

### 1️⃣ Auth 模块

| 测试文件 | 测试内容 | 断言数 |
|---------|---------|:-----:|
| `01_register_test.ps1` | 用户注册接口测试 | 15 |
| `02_login_test.ps1` | 用户登录接口测试 | 14 |
| `03_logout_test.ps1` | 用户登出接口测试 | 8 |
| `04_auth_flow_test.ps1` | 注册→登录→登出完整流程测试 | 16 |
| **合计** | | **53** |

**覆盖接口**：
- `POST /api/v1/auth/register` — 用户注册
- `POST /api/v1/auth/login` — 用户登录
- `POST /api/v1/auth/logout` — 用户登出

### 2️⃣ Product 模块

| 测试文件 | 测试内容 | 断言数 |
|---------|---------|:-----:|
| `01_create_product_test.py` | 商品创建接口测试 | 15 |
| `02_query_product_test.py` | 商品查询接口测试 | 20 |
| `03_update_product_test.py` | 商品更新/下架/补货测试 | 21 |
| `04_product_flow_test.py` | 完整业务流程测试 | 65 |
| **合计** | | **121** |

**覆盖接口**：
- `POST /api/v1/products` — 创建商品
- `GET /api/v1/products` — 查询商品列表
- `GET /api/v1/products/{id}` — 查询单个商品
- `PUT /api/v1/products/{id}` — 更新商品
- `PATCH /api/v1/products/{id}/status` — 下架/上架商品
- `PATCH /api/v1/products/{id}/stock` — 补货

### 3️⃣ Order 模块

| 测试文件 | 测试内容 | 断言数 |
|---------|---------|:-----:|
| `01_create_order_test.py` | 订单创建接口测试 | 15 |
| `02_query_order_test.py` | 订单查询接口测试 | 20 |
| `03_pay_order_test.py` | 订单支付接口测试 | 21 |
| `04_order_flow_test.py` | 完整业务流程测试 | 65 |
| **合计** | | **121** |

**覆盖接口**：
- `POST /api/v1/orders` — 创建订单
- `GET /api/v1/orders` — 查询订单列表
- `GET /api/v1/orders/{id}` — 查询单个订单
- `PUT /api/v1/orders/{id}/status` — 更新订单状态
- `POST /api/v1/orders/{id}/pay` — 支付订单
- `POST /api/v1/orders/{id}/cancel` — 取消订单

---

## 🧪 测试框架架构

### Python 测试框架（Product / Order 模块）

两个 Python 模块共享相同的框架设计：

```
run_all_tests.py          # 入口：环境管理 + 测试调度
├── env_manager.py        # 环境管理器（重置DB → 编译 → 启动 → 停止）
├── api_client.py         # 通用 API 客户端（请求封装、响应校验）
├── 01_xxx_test.py        # 测试套件 1
├── 02_xxx_test.py        # 测试套件 2
├── 03_xxx_test.py        # 测试套件 3
└── 04_xxx_flow_test.py   # 测试套件 4（完整业务流程）
```

**自动化流程**（默认模式）：
```
① 检查环境 (Java, Maven, Python, requests)
② 重置数据库 (DROP表 → 重建表)
③ Maven编译 (mvn clean compile)
④ 启动后端 (mvn spring-boot:run)
⑤ 等待就绪 (轮询 /actuator/health, 超时90秒)
⑥ 运行测试 (4个测试套件)
⑦ 停止后端 (taskkill / 发送SIGTERM)
```

### PowerShell 测试框架（Auth 模块）

```
run_all_tests.ps1         # 入口：环境管理 + 测试调度
├── 01_register_test.ps1  # 测试套件 1
├── 02_login_test.ps1     # 测试套件 2
├── 03_logout_test.ps1    # 测试套件 3
└── 04_auth_flow_test.ps1 # 测试套件 4（完整业务流程）
```

---

## 📁 测试结果说明

每次运行测试后，结果以 JSON 格式保存在 `assets/test-results/<module>/` 目录下：

| 文件 | 内容 |
|------|------|
| `all_tests_summary.json` | 汇总信息（总用例数、通过数、失败数、通过率、运行时间） |
| `01_xxx_result.json` | 各测试套件的详细结果（逐用例展示 PASS/FAIL、请求/响应数据） |
| `02_xxx_result.json` | 同上 |
| `03_xxx_result.json` | 同上 |
| `04_xxx_flow_result.json` | 同上 |

测试报告（`.md` 文件）基于这些 JSON 数据生成，确保数据真实可追溯。

---

## 📖 相关文档

| 文档 | 说明 |
|------|------|
| `Auth模块测试报告.md` | Auth 模块详细测试报告（含数据库验证） |
| `Product模块测试报告.md` | Product 模块详细测试报告（含数据库验证） |
| `Order模块测试报告.md` | Order 模块详细测试报告（含数据库验证） |
| `assets/test-scripts/product_python/README.md` | Product Python 测试框架详细说明 |
| `docs/工作过程记录/` | 各模块问题分析与修复历程 |

---

## ⚙️ 环境要求

| 工具 | 版本要求 | 用途 |
|:----:|:--------:|:----:|
| Java | JDK 17+ | 运行后端服务 |
| Maven | 3.8+ | 编译后端代码 |
| Python | 3.8+ | 运行 Python 测试脚本 |
| PostgreSQL | 14+ | 数据库 |
| PowerShell | 5.1+ | 运行 Auth 测试脚本 |
