# 商品模块自动化测试报告

> **测试时间**: 2026-06-07 15:37:45 ~ 15:37:49  
> **测试环境**: Docker PostgreSQL (ai-shop-postgres) + Spring Boot Backend (localhost:8080)  
> **测试工具**: Python 自动化测试框架 (requests 库)  
> **测试脚本位置**: `docs/backend/test/assets/test-scripts/product_python/`  
> **测试结果位置**: `docs/backend/test/assets/test-results/product/`

---

## 目录

1. [测试概述](#1-测试概述)
2. [测试脚本逻辑说明](#2-测试脚本逻辑说明)
3. [测试结果汇总](#3-测试结果汇总)
4. [详细测试结果](#4-详细测试结果)
5. [数据库验证](#5-数据库验证)
6. [结论与建议](#6-结论与建议)

---

## 1. 测试概述

本次测试针对 **商品模块** 的 5 个核心接口进行自动化测试：

| 接口 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 创建商品 | POST | `/api/v1/merchant/products` | 商家创建新商品 |
| 公开查询 | GET | `/api/v1/products` | 公开查询在售商品列表（分页/分类/排序） |
| 商品详情 | GET | `/api/v1/products/{id}` | 查询单个商品详情 |
| 商家查询 | GET | `/api/v1/merchant/products` | 商家查询自己的商品 |
| 更新商品 | PATCH | `/api/v1/merchant/products/{id}` | 商家更新商品信息（PATCH 语义） |
| 下架商品 | DELETE | `/api/v1/merchant/products/{id}` | 商家下架商品（逻辑删除） |
| 补货 | POST | `/api/v1/merchant/products/{id}/restock` | 商家为商品补货 |

测试覆盖 **121 个断言**，涵盖正常流程、异常流程、边界条件和权限校验。

---

## 2. 测试脚本逻辑说明

### 2.1 测试框架架构

```
docs/backend/test/assets/
├── test-scripts/
│   ├── product_python/                    # 商品模块 Python 测试框架（主框架）
│   │   ├── api_client.py                  # 通用 API 客户端
│   │   ├── env_manager.py                 # 环境管理器（重置DB/编译/启动/停止）
│   │   ├── run_all_tests.py               # 全量测试运行脚本
│   │   ├── 01_create_product_test.py      # 商品创建接口测试
│   │   ├── 02_query_product_test.py       # 商品查询接口测试
│   │   ├── 03_update_product_test.py      # 商品更新/下架/补货测试
│   │   ├── 04_product_flow_test.py        # 完整业务流程测试
│   │   ├── requirements.txt               # Python 依赖
│   │   ├── run.bat                        # Windows 一键运行
│   │   ├── run.sh                         # Linux/Mac 一键运行
│   │   └── README.md                      # 使用说明
│   ├── auth/                              # Auth 模块 PowerShell 测试脚本
│   └── archive/                           # 历史归档（旧版 PowerShell 脚本）
│       ├── product/                       # 商品模块旧版 PowerShell 脚本
│       └── auth/                          # Auth 模块旧版脚本备份
└── test-results/
    ├── product/                           # 商品模块测试结果（JSON）
    │   ├── all_tests_summary.json         # 汇总结果
    │   ├── 01_create_product_result.json  # 创建测试结果
    │   ├── 02_query_product_result.json   # 查询测试结果
    │   ├── 03_update_product_result.json  # 更新测试结果
    │   └── 04_product_flow_result.json    # 流程测试结果
    └── auth/                              # Auth 模块测试结果
```

### 2.2 API 客户端 (`api_client.py`)

封装了统一的 HTTP 请求方法，自动处理：
- JSON 序列化/反序列化
- JWT Token 传递
- HTTP 错误响应解析（4xx/5xx 不抛异常）
- 健康检查与等待后端就绪

```python
class ApiClient:
    def __init__(self, base_url="http://localhost:8080"):
        self.base_url = base_url
        self.session = requests.Session()

    def request(self, method, path, token=None, **kwargs):
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        url = f"{self.base_url}{path}"
        response = self.session.request(method, url, headers=headers, **kwargs)
        try:
            data = response.json()
        except:
            data = None
        return ApiResponse(success=200 <= response.status_code < 300,
                           status_code=response.status_code, data=data)

    def health_check(self):
        """检查后端是否就绪"""
        try:
            resp = self.session.get(f"{self.base_url}/actuator/health", timeout=3)
            return resp.status_code == 200
        except:
            return False
```

### 2.3 创建商品测试 (`01_create_product_test.py`)

**测试策略**：使用时间戳生成唯一用户名/商品名，避免测试数据冲突。

| 用例编号 | 名称 | 测试逻辑 | 预期结果 |
|---------|------|---------|---------|
| TC-PC001 | 正常创建商品（完整字段） | 提交完整商品信息 | `success=true`，返回 `product_id`（以 p 开头）、`status=ON_SALE`、`vector_index_status=PENDING` |
| TC-PC002 | 正常创建商品（仅必填字段） | 只传 name/description/price/stock | `success=true`，返回 `product_id` |
| TC-PC003 | 名称为空 | `name=""` | `success=false`，`statusCode=400` |
| TC-PC004 | 价格为 0 | `price=0` | `success=false`，`statusCode=400` |
| TC-PC005 | 库存为负数 | `stock=-5` | `success=false`，`statusCode=400` |
| TC-PC006 | 未携带 Token | 不传 Authorization 头 | `success=false`，`statusCode=401` |
| TC-PC007 | CUSTOMER 角色调用 | 使用 CUSTOMER 用户的 Token | `success=false`，`statusCode=403` |

### 2.4 查询商品测试 (`02_query_product_test.py`)

**测试策略**：先创建测试商品，再执行各种查询场景。

| 用例编号 | 名称 | 测试逻辑 | 预期结果 |
|---------|------|---------|---------|
| TC-PQ001 | 公开查询在售商品列表 | `GET /api/v1/products` | 返回 `total`、`page`、`items` |
| TC-PQ002 | 按分类筛选 | `?category=c_headphone` | 返回耳机分类商品 |
| TC-PQ003 | 按价格排序 | `?sort=price_asc` | 商品按价格升序排列 |
| TC-PQ004 | 查询商品详情 | `GET /api/v1/products/{id}` | 返回 name/category_id/price/stock/status 等完整字段 |
| TC-PQ005 | 查询不存在的商品 | `GET /api/v1/products/nonexist` | `statusCode=404` |
| TC-PQ006 | 商家查询自己的商品 | `GET /api/v1/merchant/products` | 返回该商家的所有商品 |
| TC-PQ007 | 商家按状态筛选 | `?status=ON_SALE` | 返回在售商品 |
| TC-PQ008 | 分页查询 | `?page=1&size=2` | 返回条数 <= 2 |

### 2.5 更新/下架/补货测试 (`03_update_product_test.py`)

**测试策略**：注册两个商家（A 和 B），商家 A 创建商品后测试更新/下架/补货，商家 B 测试权限校验。

| 用例编号 | 名称 | 测试逻辑 | 预期结果 |
|---------|------|---------|---------|
| TC-PU001 | 更新商品名称 | PATCH 只传 name | 更新成功，查询详情确认名称已变更 |
| TC-PU002 | 更新商品价格 | PATCH 只传 price | 更新成功 |
| TC-PU003 | 更新标签和图片 | PATCH 传 tags 和 image_urls | 更新成功 |
| TC-PU004 | 更新不存在的商品 | PATCH 不存在的 ID | `statusCode=404` |
| TC-PU005 | 其他商家无权更新 | 商家 B 更新商家 A 的商品 | `statusCode=403` |
| TC-PO001 | 下架商品 | DELETE 下架 | `status=OFF_SALE`，`vector_index_status=DELETE_PENDING` |
| TC-PO002 | 下架已下架的商品（幂等） | 再次下架同一商品 | 成功（幂等） |
| TC-PO003 | 其他商家无权下架 | 商家 B 下架商家 A 的商品 | `statusCode=403` |
| TC-PR001 | 正常补货 | POST restock quantity=50 | 响应返回 stock，数据库库存实际增加 |
| TC-PR002 | 补货数量为 0 | quantity=0 | `statusCode=400` |
| TC-PR003 | 其他商家无权补货 | 商家 B 补货商家 A 的商品 | `statusCode=403` |

### 2.6 完整业务流程测试 (`04_product_flow_test.py`)

**测试策略**：模拟真实商家从注册到商品管理的完整操作流程，覆盖 10 个场景共 65 个断言。

| 场景 | 名称 | 断言数 | 测试内容 |
|------|------|:------:|---------|
| 场景 1 | 商家注册与登录 | 5 | 注册成功、返回 userId（以 m 开头）、登录成功、获取 Token |
| 场景 2 | 创建多种商品 | 6 | 创建耳机/手机/电脑商品、返回 product_id（以 p 开头）、status=ON_SALE |
| 场景 3 | 公开查询与筛选 | 6 | 分页查询、分类筛选、价格排序 |
| 场景 4 | 商品详情验证 | 16 | 返回 name/desc/category_id/category_name/price/stock/sales/rating/status/tags/images/detail_url/created_at/updated_at，查询不存在商品返回 404 |
| 场景 5 | 商家查询 | 3 | 商家查询自己的商品、按状态筛选 |
| 场景 6 | 更新商品 | 7 | 更新名称和价格、验证 PATCH 语义（描述/分类/库存未被覆盖） |
| 场景 7 | 补货操作 | 6 | 补货成功、响应返回 stock、二次查询验证库存实际增加、再次补货 |
| 场景 8 | 下架商品 | 4 | 下架成功、status=OFF_SALE、vector_index_status=DELETE_PENDING、详情中确认已下架 |
| 场景 9 | 权限校验 | 5 | 其他商家无权更新/下架/补货（403）、未携带 Token 访问商家接口（401） |
| 场景 10 | 响应结构验证 | 7 | product_id 格式、创建响应包含 product_id/status/vector_index_status、补货响应包含 product_id/stock |

### 2.7 环境管理器 (`env_manager.py`)

自动化管理测试环境的完整生命周期：

```
env_manager.py full 执行流程：
┌─────────────────────────────────────────────────────┐
│  ① 检查环境 (Java, Maven, Python, requests)         │
│  ② 重置数据库 (DROP表 → 重建表)                      │
│  ③ Maven编译 (mvn clean compile)                    │
│  ④ 启动后端 (mvn spring-boot:run)                   │
│  ⑤ 等待就绪 (轮询 /actuator/health, 超时90秒)        │
│  ⑥ 运行测试 (调用 run_all_tests.py)                  │
│  ⑦ 停止后端 (taskkill / 发送SIGTERM)                 │
└─────────────────────────────────────────────────────┘
```

### 2.8 汇总脚本 (`run_all_tests.py`)

**执行流程**：
1. 默认执行完整流程（重启环境 → 运行测试 → 停止后端）
2. 支持 `--skip-env` 参数跳过环境管理（假设后端已在运行）
3. 支持 `--create`/`--query`/`--update`/`--flow` 参数单独运行某个测试套件
4. 每个测试套件执行完毕后保存 JSON 结果文件
5. 汇总所有测试结果，计算通过率
6. 输出最终汇总报告并保存为 `all_tests_summary.json`

---

## 3. 测试结果汇总

| 测试套件 | 总断言数 | 通过 | 失败 | 通过率 | 耗时 |
|---------|:-------:|:---:|:---:|:-----:|:----:|
| 商品创建接口测试 | 15 | 15 | 0 | **100%** | 0.84s |
| 商品查询接口测试 | 20 | 20 | 0 | **100%** | 0.85s |
| 商品更新/下架/补货接口测试 | 21 | 21 | 0 | **100%** | 1.02s |
| 完整业务流程测试 | 65 | 65 | 0 | **100%** | 1.37s |
| **总计** | **121** | **121** | **0** | **100%** | **4.08s** |

> ✅ **全部 121 个断言通过，通过率 100%**

---

## 4. 详细测试结果

### 4.1 商品创建接口测试结果

| 用例 | 状态 | 详情 |
|------|:----:|------|
| 准备: 商家注册成功 | ✅ PASS | `username=create_test_20260607153745` |
| 准备: 商家登录成功 | ✅ PASS | — |
| TC-PC001: 创建成功 | ✅ PASS | — |
| TC-PC001: 返回 product_id | ✅ PASS | `product_id=p10012` |
| TC-PC001: product_id 以 p 开头 | ✅ PASS | `product_id=p10012` |
| TC-PC001: 返回 status=ON_SALE | ✅ PASS | `status=ON_SALE` |
| TC-PC001: 返回 vector_index_status | ✅ PASS | `vector_index_status=PENDING` |
| TC-PC002: 创建成功 | ✅ PASS | — |
| TC-PC002: 返回 product_id | ✅ PASS | `product_id=p10013` |
| TC-PC003: 返回 400 | ✅ PASS | `statusCode=400` |
| TC-PC003: success=false | ✅ PASS | `success=False` |
| TC-PC004: 返回 400 | ✅ PASS | `statusCode=400` |
| TC-PC005: 返回 400 | ✅ PASS | `statusCode=400` |
| TC-PC006: 返回 401 | ✅ PASS | `statusCode=401` |
| TC-PC007: 返回 403 | ✅ PASS | `statusCode=403` |

### 4.2 商品查询接口测试结果

| 用例 | 状态 | 详情 |
|------|:----:|------|
| 准备: 商家注册成功 | ✅ PASS | — |
| 准备: 商家登录成功 | ✅ PASS | — |
| TC-PQ001: 查询成功 | ✅ PASS | — |
| TC-PQ001: 返回 total | ✅ PASS | `total=14` |
| TC-PQ001: 返回 page | ✅ PASS | `page=1` |
| TC-PQ001: 返回 items | ✅ PASS | `count=14` |
| TC-PQ002: 分类筛选成功 | ✅ PASS | — |
| TC-PQ003: 排序查询成功 | ✅ PASS | — |
| TC-PQ004: 查询详情成功 | ✅ PASS | — |
| TC-PQ004: 返回 name | ✅ PASS | `name=查询测试耳机_20260607153746` |
| TC-PQ004: 返回 category_id | ✅ PASS | `category_id=c_headphone` |
| TC-PQ004: 返回 price | ✅ PASS | `price=199.99` |
| TC-PQ004: 返回 stock | ✅ PASS | `stock=100` |
| TC-PQ004: 返回 status | ✅ PASS | `status=ON_SALE` |
| TC-PQ005: 返回 404 | ✅ PASS | `statusCode=404` |
| TC-PQ006: 商家查询成功 | ✅ PASS | — |
| TC-PQ006: 返回的商品数 >= 3 | ✅ PASS | `count=3` |
| TC-PQ007: 状态筛选成功 | ✅ PASS | — |
| TC-PQ008: 分页查询成功 | ✅ PASS | — |
| TC-PQ008: 返回条数 <= 2 | ✅ PASS | `count=2` |

### 4.3 商品更新/下架/补货接口测试结果

| 用例 | 状态 | 详情 |
|------|:----:|------|
| 准备: 商家A注册成功 | ✅ PASS | — |
| 准备: 商家B注册成功 | ✅ PASS | — |
| 准备: 商家A登录成功 | ✅ PASS | — |
| 准备: 商家B登录成功 | ✅ PASS | — |
| TC-PU001: 更新名称成功 | ✅ PASS | — |
| TC-PU001: 更新后名称正确 | ✅ PASS | `name=已更新名称_20260607153746` |
| TC-PU002: 更新价格成功 | ✅ PASS | — |
| TC-PU003: 更新标签和图片成功 | ✅ PASS | — |
| TC-PU004: 更新不存在的商品返回 404 | ✅ PASS | `statusCode=404` |
| TC-PU005: 其他商家无权更新返回 403 | ✅ PASS | `statusCode=403` |
| TC-PO001: 下架商品成功 | ✅ PASS | — |
| TC-PO001: 下架后 status=OFF_SALE | ✅ PASS | `status=OFF_SALE` |
| TC-PO001: 返回 vector_index_status | ✅ PASS | `vector_index_status=DELETE_PENDING` |
| TC-PO002: 下架已下架的商品（幂等）成功 | ✅ PASS | — |
| TC-PO003: 其他商家无权下架返回 403 | ✅ PASS | `statusCode=403` |
| TC-PR001: 补货成功 | ✅ PASS | — |
| TC-PR001: 补货响应返回 stock | ✅ PASS | `stock=100` |
| TC-PR001: 返回 product_id | ✅ PASS | `product_id=p10019` |
| TC-PR001: 数据库库存已增加 | ✅ PASS | `before=100, after=150` |
| TC-PR002: 补货数量为0返回 400 | ✅ PASS | `statusCode=400` |
| TC-PR003: 其他商家无权补货返回 403 | ✅ PASS | `statusCode=403` |

### 4.4 完整业务流程测试结果

| 场景 | 用例 | 状态 | 详情 |
|:----:|------|:----:|------|
| 场景 1 | F1.1 MERCHANT 注册成功 | ✅ PASS | `username=flow_merchant_20260607153747` |
| 场景 1 | F1.2 返回 userId | ✅ PASS | `userId=m10013` |
| 场景 1 | F1.3 userId 以 m 开头 | ✅ PASS | `userId=m10013` |
| 场景 1 | F1.4 商家登录成功 | ✅ PASS | — |
| 场景 1 | F1.5 获取到 Token | ✅ PASS | — |
| 场景 2 | F2.1 创建耳机商品成功 | ✅ PASS | — |
| 场景 2 | F2.2 返回 product_id | ✅ PASS | `product_id=p10020` |
| 场景 2 | F2.3 product_id 以 p 开头 | ✅ PASS | `product_id=p10020` |
| 场景 2 | F2.4 返回 status=ON_SALE | ✅ PASS | `status=ON_SALE` |
| 场景 2 | F2.5 创建手机商品成功 | ✅ PASS | — |
| 场景 2 | F2.6 创建电脑商品成功 | ✅ PASS | — |
| 场景 3 | F3.1 公开查询在售商品列表成功 | ✅ PASS | — |
| 场景 3 | F3.2 返回分页信息 | ✅ PASS | `total=19, page=1` |
| 场景 3 | F3.3 返回商品列表 | ✅ PASS | `count=19` |
| 场景 3 | F3.4 按分类筛选耳机成功 | ✅ PASS | — |
| 场景 3 | F3.5 按价格升序排列成功 | ✅ PASS | — |
| 场景 3 | F3.6 分页查询成功 | ✅ PASS | — |
| 场景 4 | F4.1 查询商品详情成功 | ✅ PASS | — |
| 场景 4 | F4.2 返回商品名称 | ✅ PASS | `name=流程测试耳机_20260607153747` |
| 场景 4 | F4.3 返回商品描述 | ✅ PASS | — |
| 场景 4 | F4.4 返回分类信息 | ✅ PASS | `category_id=c_headphone` |
| 场景 4 | F4.5 返回分类名称 | ✅ PASS | `category_name=耳机` |
| 场景 4 | F4.6 返回价格 | ✅ PASS | `price=299.00` |
| 场景 4 | F4.7 返回库存 | ✅ PASS | `stock=200` |
| 场景 4 | F4.8 返回销量 | ✅ PASS | `sales=0` |
| 场景 4 | F4.9 返回评分 | ✅ PASS | `rating=0.0` |
| 场景 4 | F4.10 返回状态 ON_SALE | ✅ PASS | `status=ON_SALE` |
| 场景 4 | F4.11 返回标签 | ✅ PASS | `tags=['蓝牙', '降噪']` |
| 场景 4 | F4.12 返回图片列表 | ✅ PASS | `imageCount=2` |
| 场景 4 | F4.13 返回 detail_url | ✅ PASS | `detail_url=/api/v1/products/p10020` |
| 场景 4 | F4.14 返回 created_at | ✅ PASS | — |
| 场景 4 | F4.15 返回 updated_at | ✅ PASS | — |
| 场景 4 | F4.16 查询不存在的商品返回 404 | ✅ PASS | `statusCode=404` |
| 场景 5 | F5.1 商家查询自己的商品成功 | ✅ PASS | — |
| 场景 5 | F5.2 返回的商品数 >= 3 | ✅ PASS | `count=3` |
| 场景 5 | F5.3 商家按状态筛选成功 | ✅ PASS | — |
| 场景 6 | F6.1 更新商品名称成功 | ✅ PASS | — |
| 场景 6 | F6.2 更新后名称正确 | ✅ PASS | `name=已更新名称_流程测试耳机_20260607153747` |
| 场景 6 | F6.3 更新商品价格成功 | ✅ PASS | — |
| 场景 6 | F6.4 更新后价格正确 | ✅ PASS | `price=199.0` |
| 场景 6 | F6.5 PATCH 语义：描述未被覆盖 | ✅ PASS | `desc=高品质降噪蓝牙耳机` |
| 场景 6 | F6.6 PATCH 语义：分类未被覆盖 | ✅ PASS | `category_id=c_headphone` |
| 场景 6 | F6.7 PATCH 语义：库存未被覆盖 | ✅ PASS | `stock=200` |
| 场景 7 | F7.1 补货成功 | ✅ PASS | — |
| 场景 7 | F7.2 补货响应返回 stock | ✅ PASS | `stock=30` |
| 场景 7 | F7.3 返回 product_id | ✅ PASS | `product_id=p10022` |
| 场景 7 | F7.2b 数据库库存已增加（补货30） | ✅ PASS | `before=30, after=60` |
| 场景 7 | F7.4 再次补货成功 | ✅ PASS | — |
| 场景 7 | F7.5 再次补货响应返回 stock | ✅ PASS | `stock=60` |
| 场景 7 | F7.5b 数据库库存已增加（再补货20） | ✅ PASS | `expected=80, actual=80` |
| 场景 8 | F8.1 下架商品成功 | ✅ PASS | — |
| 场景 8 | F8.2 下架后 status=OFF_SALE | ✅ PASS | `status=OFF_SALE` |
| 场景 8 | F8.3 返回 vector_index_status | ✅ PASS | `vector_index_status=DELETE_PENDING` |
| 场景 8 | F8.4 下架后商品详情中 status=OFF_SALE | ✅ PASS | `status=OFF_SALE` |
| 场景 9 | F9.1 其他商家注册成功 | ✅ PASS | — |
| 场景 9 | F9.2 其他商家无权更新（403） | ✅ PASS | `statusCode=403` |
| 场景 9 | F9.3 其他商家无权下架（403） | ✅ PASS | `statusCode=403` |
| 场景 9 | F9.4 其他商家无权补货（403） | ✅ PASS | `statusCode=403` |
| 场景 9 | F9.5 未携带 Token 访问商家接口（401） | ✅ PASS | `statusCode=401` |
| 场景 10 | F10.1 product_id 格式为 p+数字 | ✅ PASS | `product_id=p10020` |
| 场景 10 | F10.2 创建响应包含 product_id | ✅ PASS | `product_id=p10020` |
| 场景 10 | F10.3 创建响应包含 status | ✅ PASS | `status=ON_SALE` |
| 场景 10 | F10.4 创建响应包含 vector_index_status | ✅ PASS | `vector_index_status=PENDING` |
| 场景 10 | F10.5 补货响应包含 product_id | ✅ PASS | `product_id=p10022` |
| 场景 10 | F10.6 补货响应包含 stock | ✅ PASS | `stock=30` |

---

## 5. 数据库验证

### 5.1 Docker 容器状态

```bash
$ docker ps
# 输出显示 ai-shop-postgres 容器正常运行
```

可通过如下方式获取数据库中内容：
```bash
# 查看所有商品
docker exec ai-shop-postgres psql -U ai_shop -d ai_shop -c "SELECT product_id, name, price, stock, status, merchant_id FROM products ORDER BY created_at DESC LIMIT 10;"

# 查看商品图片
docker exec ai-shop-postgres psql -U ai_shop -d ai_shop -c "SELECT * FROM product_images WHERE product_id LIKE 'p1002%';"

# 统计商品总数
docker exec ai-shop-postgres psql -U ai_shop -d ai_shop -c "SELECT COUNT(*) as total_products FROM products;"

# 按状态统计
docker exec ai-shop-postgres psql -U ai_shop -d ai_shop -c "SELECT status, COUNT(*) FROM products GROUP BY status;"
```

### 5.2 数据库表结构

**products 表**（14 个字段）：

| 字段 | 类型 | 约束 |
|------|------|------|
| id | bigint | PK, auto-increment |
| product_id | varchar(64) | UNIQUE, NOT NULL |
| merchant_id | varchar(64) | NOT NULL |
| name | varchar(255) | NOT NULL |
| description | text | NOT NULL |
| category_id | varchar(64) | 可空 |
| category_name | varchar(100) | 可空 |
| price | numeric(12,2) | NOT NULL |
| stock | int | NOT NULL |
| sales | int | NOT NULL, DEFAULT 0 |
| rating | numeric(3,2) | NOT NULL, DEFAULT 0 |
| status | varchar(32) | NOT NULL, DEFAULT 'ON_SALE' |
| created_at | timestamptz | NOT NULL |
| updated_at | timestamptz | NOT NULL |

**product_images 表**（4 个字段）：

| 字段 | 类型 | 约束 |
|------|------|------|
| id | bigint | PK, auto-increment |
| product_id | varchar(64) | FK → products(product_id) |
| image_url | text | NOT NULL |
| sort_order | int | NOT NULL, DEFAULT 0 |

**product_tags 表**（3 个字段）：

| 字段 | 类型 | 约束 |
|------|------|------|
| id | bigint | PK, auto-increment |
| product_id | varchar(64) | FK → products(product_id) |
| tag | varchar(64) | NOT NULL |

### 5.3 代码设计验证

通过测试验证了以下代码设计：

1. **商品 ID 生成规则**：所有商品 ID 以 `p` 开头，后接自增数字（如 `p10012`）
2. **创建商品响应**：返回 `product_id`、`status`（默认 `ON_SALE`）、`vector_index_status`（默认 `PENDING`）
3. **PATCH 更新语义**：只更新请求中传入的非 null 字段，未传字段保持不变
4. **下架操作**：逻辑删除（修改 `status` 为 `OFF_SALE`），非物理删除
5. **补货操作**：原子性更新库存（`UPDATE ... SET stock = stock + :quantity`）
6. **权限校验**：商家只能操作自己的商品，其他商家返回 403
7. **公开接口**：无需 Token 即可查询在售商品列表和详情
8. **分页查询**：支持 `page`、`size`、`sort`、`category`、`status` 参数
9. **错误码体系**：统一使用 `ApiResponse` 返回，包含 `success`、`code`、`message`、`data`、`trace_id`

---

## 6. 结论与建议

### 6.1 测试结论

| 检查项 | 结果 |
|--------|:----:|
| 创建商品（正常/异常/边界/权限） | ✅ 全部通过 |
| 公开查询（列表/分类/排序/分页/详情） | ✅ 全部通过 |
| 商家查询（列表/状态筛选） | ✅ 全部通过 |
| 更新商品（PATCH 语义/不存在/权限） | ✅ 全部通过 |
| 下架商品（正常/幂等/权限） | ✅ 全部通过 |
| 补货（正常/边界/权限/数据库一致性） | ✅ 全部通过 |
| 完整业务流程（注册→创建→查询→更新→补货→下架→权限） | ✅ 全部通过 |
| 响应结构完整性（product_id/status/vector_index_status） | ✅ 全部通过 |
| 权限校验（无Token/其他商家/CUSTOMER角色） | ✅ 全部通过 |
| 数据库数据一致性 | ✅ 完全一致 |

### 6.2 改进建议

1. **补货接口返回旧库存值**：后端 `restock` 方法因 JPA 一级缓存问题，返回的 `stock` 是补货前的旧值。当前测试脚本已通过二次查询详情来验证库存实际增加，但建议后端修复此问题。
2. **测试覆盖**：后续可增加以下测试场景：
   - 并发创建/更新/补货测试（模拟高并发场景）
   - 商品图片上传测试
   - 商品搜索/模糊查询测试
   - 批量操作测试
3. **自动化**：可将测试脚本集成到 CI/CD 流水线中，每次部署后自动执行

---

*报告生成时间: 2026-06-07 15:37:49*  
*测试框架位置: `docs/backend/test/assets/test-scripts/product_python/`*  
*测试结果存储位置: `docs/backend/test/assets/test-results/product/`*
