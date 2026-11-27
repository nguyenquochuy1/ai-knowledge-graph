# AI Project Knowledge Graph — Product & Technical Concept

## 1. Mục tiêu

Xây dựng một hệ thống AI Agent giúp team IT biến toàn bộ knowledge của một project thành một **Project Knowledge Graph** có thể visualise trên Web.

Nguồn dữ liệu chính:

1. Customer Documents
   - Screen Spec
   - SRS / Requirement
   - Business Rule
   - API Spec
   - DB Spec
   - Excel / Word / PDF
2. Jira
   - Epic
   - Story
   - Task
   - Bug
   - Comment
   - Assignee
   - Status
   - Sprint
3. Source Code / Git (phase sau)
   - Repository
   - Commit
   - Class
   - Method
   - Test

Mục tiêu cuối cùng:

> Không chỉ tạo chatbot đọc document, mà xây dựng "bộ não" của project, trong đó Screen, Requirement, Jira, API, Service, DB, Test và Source Code có thể refer tới nhau.

---

# 2. Core Concept

## 2.1 Input

Customer cung cấp:

```text
Customer Documents
        +
Jira Tickets
        +
Source Code / Git
```

## 2.2 Processing

```text
Documents
   ↓
Document Parser
   ↓
Chunking
   ↓
LLM / AI Agent
   ↓
Structured Requirement / Screen Data
   ↓
Relationship Extraction
   ↓
Knowledge Graph
```

Jira:

```text
Jira API
   ↓
Jira Data Extraction
   ↓
Normalize
   ↓
Relationship Matching
   ↓
Knowledge Graph
```

## 2.3 Output

Web UI hiển thị:

- Screen Flow
- Requirement Graph
- Jira Relationship
- API Relationship
- Service Relationship
- DB Relationship
- Test Relationship
- Impact Analysis
- Traceability
- AI Q&A

---

# 3. Ví dụ Screen Spec

Customer document:

```text
Screen: SCR-004 Product Detail

- Display product name
- Display price
- Display stock
- User can add product to cart
- User can proceed to checkout
```

AI phải extract thành structured data:

```json
{
  "id": "SCR-004",
  "type": "SCREEN",
  "name": "Product Detail",
  "requirements": [
    "REQ-023",
    "REQ-024",
    "REQ-025"
  ],
  "actions": [
    {
      "name": "Add to Cart",
      "target": "SCR-005"
    },
    {
      "name": "Checkout",
      "target": "SCR-006"
    }
  ],
  "source": {
    "document": "CustomerSpec.pdf",
    "page": 82
  }
}
```

---

# 4. Screen Knowledge Graph

Ví dụ:

```text
                    [SCR-001]
                       Login
                         |
                       NEXT
                         ↓
                    [SCR-002]
                       Home
                         |
                     SEARCH
                         ↓
                    [SCR-003]
                  Product Search
                         |
                    SELECT
                         ↓
                    [SCR-004]
                 Product Detail
                    /         \
             ADD_CART        CHECKOUT
                 /              \
                ↓                ↓
           [SCR-005]          [SCR-006]
              Cart             Checkout
                                  |
                                PAY
                                  ↓
                             [SCR-007]
                              Payment
```

Important:

Không chỉ tạo một diagram.

Phải lưu relationship thành data.

Ví dụ:

```json
{
  "source": "SCR-004",
  "relationship": "NAVIGATES_TO",
  "target": "SCR-005",
  "trigger": "ADD_CART",
  "sourceEvidence": {
    "document": "CustomerSpec.pdf",
    "page": 82
  },
  "confidence": 0.96,
  "status": "AI_SUGGESTED"
}
```

---

# 5. Node Types

Initial node types:

```text
PROJECT
DOCUMENT
SCREEN
REQUIREMENT
BUSINESS_RULE
JIRA_EPIC
JIRA_STORY
JIRA_TASK
JIRA_BUG
API
SERVICE
DATABASE
TABLE
USER
TEST_CASE
SOURCE_FILE
CLASS
METHOD
GIT_COMMIT
```

MVP có thể bắt đầu với:

```text
DOCUMENT
SCREEN
REQUIREMENT
JIRA_TASK
API
DATABASE
TEST_CASE
```

---

# 6. Relationship Types

## Screen

```text
SCREEN
 ├── NAVIGATES_TO → SCREEN
 ├── IMPLEMENTS → REQUIREMENT
 ├── CALLS → API
 ├── USES → SERVICE
 ├── READS → TABLE
 ├── WRITES → TABLE
 └── VERIFIED_BY → TEST_CASE
```

## Requirement

```text
REQUIREMENT
 ├── DEFINED_IN → DOCUMENT
 ├── IMPLEMENTED_BY → SCREEN
 ├── RELATED_TO → JIRA_TASK
 ├── IMPLEMENTED_BY → API
 └── VERIFIED_BY → TEST_CASE
```

## Jira

```text
JIRA_TASK
 ├── IMPLEMENTS → REQUIREMENT
 ├── RELATES_TO → SCREEN
 ├── IMPLEMENTS → API
 ├── ASSIGNED_TO → USER
 └── CREATED_FROM → JIRA_STORY
```

## API

```text
API
 ├── CALLED_BY → SCREEN
 ├── IMPLEMENTED_BY → SERVICE
 ├── READS → TABLE
 └── WRITES → TABLE
```

## Source Code (Phase 2/3)

```text
SERVICE
 ├── IMPLEMENTED_BY → CLASS
 └── CALLS → SERVICE

CLASS
 ├── CONTAINS → METHOD
 └── MODIFIED_BY → GIT_COMMIT

GIT_COMMIT
 └── RELATED_TO → JIRA_TASK
```

---

# 7. Jira Integration

Jira phải được xem là **Execution Data**, không đơn giản là document.

Ba tầng knowledge:

```text
SPECIFICATION
Customer Documents
       ↓
"What does customer want?"

EXECUTION
Jira
       ↓
"What is the team doing?"

IMPLEMENTATION
Git / Source Code
       ↓
"How is it actually implemented?"
```

Graph:

```text
Customer Document
       ↓
Requirement
       ↓
Jira Task
       ↓
Git Commit
       ↓
Source Code
```

---

# 8. Jira Example

Jira:

```text
PROJ-1234

Title:
Implement Product Detail

Description:
Display product name, price and stock.
Allow user to add product to cart.

Assignee:
Tanaka

Status:
In Progress

Sprint:
Sprint 18
```

AI should connect:

```text
SCR-004 Product Detail
        |
        ├── IMPLEMENTS → REQ-023
        |
        └── RELATED_TO → PROJ-1234
                              |
                              ├── Assignee: Tanaka
                              ├── Status: In Progress
                              └── Sprint: Sprint 18
```

---

# 9. AI Relationship Matching

Not every Jira ticket explicitly contains a Requirement ID.

Example:

Customer document:

```text
REQ-023

Product Detail must display stock quantity.
```

Jira:

```text
PROJ-1234

Implement Product Detail
Display stock information.
```

AI can suggest:

```text
REQ-023
   ↕
PROJ-1234

Confidence: 92%
```

Relationship status:

```text
AI_SUGGESTED
HUMAN_VERIFIED
REJECTED
AUTO_CONFIRMED
```

Do not treat an AI suggestion as guaranteed truth.

---

# 10. Source Evidence

Every AI-generated node or relationship should retain evidence.

Example:

```json
{
  "sourceEvidence": {
    "document": "CustomerSpec_v3.pdf",
    "page": 82,
    "section": "Product Detail",
    "textReference": "User can proceed to checkout..."
  }
}
```

For Jira:

```json
{
  "sourceEvidence": {
    "jiraKey": "PROJ-1234",
    "field": "description"
  }
}
```

Purpose:

- Traceability
- Audit
- Human verification
- Reduce hallucination
- Allow user to open original source

---

# 11. Confidence

AI relationships should have confidence.

Example:

```text
REQ-023 → PROJ-1234

Confidence: 0.92
Status: AI_SUGGESTED
```

Low confidence:

```text
REQ-024 → PROJ-1288

Confidence: 0.42
Status: AI_SUGGESTED
```

UI should show:

```text
⚠ Needs Review
```

---

# 12. Document vs Jira Gap Detection

Very important feature.

Example:

Customer document contains:

```text
REQ-024

Product Detail must display discount.
```

Jira contains:

```text
PROJ-1001 Product Name
PROJ-1002 Price
PROJ-1003 Stock
```

No ticket for Discount.

AI should detect:

```text
⚠ Requirement Coverage Issue

REQ-024:
"Product Detail must display Discount."

No related Jira task found.

Possible:
- Missing implementation task
- Requirement not yet planned
- Jira relationship not detected
```

---

# 13. Jira Without Requirement Detection

Jira:

```text
PROJ-1102

Add Redis cache for Product API.
```

No customer requirement mentions Redis.

AI should not automatically mark it as an error.

Instead:

```text
ℹ Unmapped Jira Task

PROJ-1102
"Add Redis cache for Product API"

No corresponding customer requirement found.

Possible classification:
- Technical task
- Internal optimization
- Infrastructure task
- Missing documentation
```

---

# 14. Document vs Jira Mismatch Detection

Customer document:

```text
Order
  ↓
Payment
  ↓
Shipping
```

Jira task history indicates:

```text
Order
  ↓
Payment
  ↓
Inventory Reservation
  ↓
Shipping
```

AI can detect:

```text
⚠ Potential Knowledge Gap

Document flow:
Order → Payment → Shipping

Jira execution indicates:
Order → Payment → Inventory Reservation → Shipping

Potential undocumented process:
Inventory Reservation
```

This should be a suggestion, not an automatic truth.

---

# 15. Impact Analysis

One of the most important features.

If:

```text
REQ-023
```

changes:

Graph traversal:

```text
REQ-023
   |
   ↓
SCR-004 Product Detail
   |
   ├── API-012
   |      |
   |      ↓
   |   ProductService
   |      |
   |      ↓
   |   PRODUCT
   |
   └── SCR-005 Cart
```

AI output:

```text
REQ-023 may affect:

Screens:
- SCR-004
- SCR-005

APIs:
- API-012

Services:
- ProductService

Database:
- PRODUCT

Tests:
- 4 test cases

Jira:
- PROJ-1234
- PROJ-1267
```

---

# 16. Web UI

Recommended architecture:

```text
                 Developer / BA / BrSE / QA
                            |
                            ↓
                    React / Angular
                            |
                       REST / SSE
                            |
                            ↓
                     Spring Boot
                            |
                      AI Service
                            |
        ┌───────────────────┼───────────────────┐
        ↓                   ↓                   ↓
     RAG Layer        Knowledge Graph       Jira API
        |                   |                   |
        ↓                   ↓                   ↓
   Vector DB             Neo4j               Jira
```

---

# 17. Web UI Main Screens

## 17.1 Project Dashboard

Display:

```text
Project Knowledge

Documents: 124
Screens: 86
Requirements: 452
Jira Tasks: 1,283
APIs: 154
DB Tables: 98
Tests: 521

AI Issues:
- 12 unmapped requirements
- 7 possible conflicts
- 18 low-confidence relationships
```

---

# 18. 17.2 Knowledge Graph

Main graph:

```text
                Customer
                   |
                   ↓
                Login
                   |
                   ↓
                 Home
                   |
                   ↓
             Product Search
                   |
                   ↓
            Product Detail
              /          \
             /            \
          API             Jira
           |                |
           ↓                ↓
        Service         PROJ-1234
           |
           ↓
          DB
```

Filters:

```text
[Screen]
[Requirement]
[Jira]
[API]
[Service]
[DB]
[Test]
```

---

# 19. 17.3 Node Detail

When user clicks:

```text
SCR-004 Product Detail
```

Show:

```text
Basic Information

ID:
SCR-004

Name:
Product Detail

Source:
CustomerSpec_v3.pdf / Page 82

Requirements:
- REQ-023
- REQ-024
- REQ-025

Jira:
- PROJ-1234
- PROJ-1267

APIs:
- GET /products/{id}
- GET /products/{id}/stock

Database:
- PRODUCT
- INVENTORY

Tests:
- TC-001
- TC-002
- TC-003
```

---

# 20. 17.4 AI Chat

User can ask:

```text
Which Jira tickets implement SCR-004?
```

or:

```text
Which requirements are not covered by Jira?
```

or:

```text
What will be affected if REQ-023 changes?
```

or:

```text
Show me the payment flow.
```

or:

```text
Where is SCR-004 implemented?
```

AI should answer with graph references and source evidence.

---

# 21. RAG

RAG is used for document retrieval.

Flow:

```text
Question
   ↓
Embedding
   ↓
Vector Search
   ↓
Relevant Document Chunks
   ↓
LLM
   ↓
Answer
```

RAG answers:

> "Where is this information documented?"

Knowledge Graph answers:

> "What is this information connected to?"

Both should work together.

---

# 22. Vector Database

For MVP:

```text
PostgreSQL
+
pgvector
```

Reason:

- Existing SQL knowledge
- Simple deployment
- One database can handle application data + vectors
- Good for MVP

Possible later alternatives:

- Qdrant
- Weaviate
- Milvus
- Pinecone

---

# 23. Knowledge Graph Database

Recommended:

```text
Neo4j
```

Purpose:

- Store nodes
- Store relationships
- Graph traversal
- Dependency analysis
- Impact analysis
- Traceability

Example:

```text
MATCH (r:Requirement)-[:IMPLEMENTED_BY]->(s:Screen)
RETURN r, s
```

---

# 24. LLM

LLM is the reasoning/language engine.

Possible local setup:

```text
Ollama
   ↓
Qwen / Llama / other suitable model
```

Possible cloud setup:

```text
OpenAI
Gemini
Claude
etc.
```

The architecture should abstract the LLM provider.

Do not hard-code the entire system to one model.

---

# 25. Ollama

Ollama is a local LLM runtime.

Example:

```text
Spring Boot
     ↓
Ollama API
     ↓
Qwen
```

Advantages:

- Local
- Private
- Easy development
- Useful for confidential customer documents

---

# 26. LangChain4j

Java framework for integrating LLM applications.

Possible role:

```text
Spring Boot
   ↓
LangChain4j
   ├── Chat Model
   ├── Embedding Model
   ├── RAG
   ├── Tool Calling
   └── AI Service
```

---

# 27. Tool Calling

Agent should be able to call tools.

Examples:

```text
searchDocument()
getRequirement()
searchJira()
getJiraIssue()
findRelatedNodes()
findImpact()
getSourceCode()
generateDiagram()
```

Flow:

```text
User
 ↓
AI Agent
 ↓
Tool
 ↓
System
 ↓
Result
 ↓
AI Agent
 ↓
User
```

---

# 28. Mermaid

Use Mermaid to render generated diagrams.

Example:

```text
graph TD
    Customer --> Login
    Login --> Home
    Home --> ProductSearch
    ProductSearch --> ProductDetail
    ProductDetail --> Cart
    Cart --> Checkout
    Checkout --> Payment
```

Do not make the LLM generate image pixels.

Prefer:

```text
LLM / Graph
   ↓
Structured Graph
   ↓
Mermaid
   ↓
Browser
```

---

# 29. SSE

Use Server-Sent Events for long-running AI operations.

Example:

```text
Upload document
       ↓
AI analyzing...
       ↓
Extracting screens...
       ↓
Extracting requirements...
       ↓
Matching Jira...
       ↓
Building graph...
       ↓
Completed
```

This gives a realtime Web UI.

---

# 30. Hallucination Prevention

The system must not blindly trust LLM output.

Rules:

1. Every extracted item should have source evidence.
2. Every relationship should have confidence.
3. AI-generated relationships should be reviewable.
4. Do not invent APIs, screens, requirements or Jira tickets.
5. Distinguish:
   - FACT
   - AI_SUGGESTION
   - HUMAN_VERIFIED
   - CONFLICT
6. Keep original source references.

---

# 31. Human-in-the-loop

Recommended relationship lifecycle:

```text
AI extracts
    ↓
AI suggests relationship
    ↓
Human reviews
    ↓
Verified / Rejected
```

Status:

```text
AI_SUGGESTED
HUMAN_VERIFIED
REJECTED
AUTO_CONFIRMED
```

---

# 32. MVP Scope

Do not build everything at once.

## Phase 1 — MVP

Implement only:

```text
PDF / Word
   ↓
Document Parser
   ↓
LLM
   ↓
Screen + Requirement Extraction
   ↓
Relationship Extraction
   ↓
PostgreSQL
   ↓
Knowledge Graph
   ↓
Web UI
   ↓
Mermaid
```

Recommended stack:

```text
Frontend:
React or Angular

Backend:
Java + Spring Boot

AI:
LangChain4j

LLM:
Ollama + suitable local model

Vector:
PostgreSQL + pgvector

Graph:
Neo4j

Diagram:
Mermaid
```

---

# 33. Phase 2

Add Jira:

```text
Jira API
   ↓
Jira Extraction
   ↓
Jira Nodes
   ↓
AI Relationship Matching
   ↓
Knowledge Graph
```

Features:

- Requirement → Jira
- Screen → Jira
- Jira → Screen
- Jira → API
- Jira → Test
- Unmapped requirement detection
- Unmapped Jira detection

---

# 34. Phase 3

Add source code:

```text
Git Repository
   ↓
Code Parser
   ↓
Class / Method / API extraction
   ↓
Knowledge Graph
```

Then:

```text
Requirement
    ↓
Screen
    ↓
Jira
    ↓
API
    ↓
Service
    ↓
Class
    ↓
Method
    ↓
Git Commit
```

---

# 35. Phase 4

Advanced AI:

- Impact Analysis
- Change Analysis
- Requirement Coverage
- Document/Jira Conflict Detection
- Missing Task Detection
- Missing Requirement Detection
- Architecture Discovery
- Test Coverage Analysis
- AI Project Q&A

---

# 36. Important Design Principle

Do NOT design the system as:

```text
PDF
 ↓
LLM
 ↓
Diagram
```

Design it as:

```text
Sources
   ↓
Extraction
   ↓
Structured Data
   ↓
Validation
   ↓
Knowledge Graph
   ↓
Views / Diagrams / Q&A
```

The graph/data is the source of truth.

The diagram is only a visualization of the graph.

---

# 37. Final Product Vision

The final system should allow a developer to ask:

```text
What is SCR-004?
```

and get:

```text
SCR-004 Product Detail

Requirements:
REQ-023, REQ-024, REQ-025

Jira:
PROJ-1234, PROJ-1267

APIs:
GET /products/{id}
GET /products/{id}/stock

Services:
ProductService

DB:
PRODUCT
INVENTORY

Tests:
TC-001 ~ TC-008

Source:
CustomerSpec_v3.pdf
Page 82
```

And ask:

```text
If REQ-023 changes, what is affected?
```

AI should traverse the graph and return:

```text
Affected Screens:
- SCR-004
- SCR-005

Affected Jira:
- PROJ-1234
- PROJ-1267

Affected APIs:
- API-012

Affected Services:
- ProductService

Affected DB:
- PRODUCT

Affected Tests:
- 4 tests
```

The final goal is:

```text
                    CUSTOMER
                       |
                       ↓
                 DOCUMENTS
                       |
                       ↓
                  REQUIREMENT
                  /     |      \
                 /      |       \
                ↓       ↓        ↓
             SCREEN    JIRA      TEST
                |       |
                ↓       ↓
               API ←── TASK
                |
                ↓
             SERVICE
                |
                ↓
              SOURCE
                |
                ↓
                DB
```

This becomes a **Project Knowledge Graph / AI Project Intelligence System**.

The core value proposition:

> "Read once, connect everything, and let the team navigate the project knowledge through a visual graph and AI."

