# Queue Requirements

## Academic context

The student was assigned Queue individually. DSA was taught in Java. The assignment requires an inventory system with CRUD using the assigned structure and visible core properties. Due date: 11 November 2026. The brief lists a Word report, source on GitHub and a project explanation video on Drive linked in the report.

Source brief: `C:\Users\Rehan-Kamboh\Downloads\K25SW_DSA_Project_OEL.docx`.

## Planned implementation

Implementation update, 4 November 2026: a custom linked-node Java Queue is present at `src/main/java/pk/shop/domain/InventoryQueue.java`. Enqueue, dequeue, peek, search, ordered update, size, empty checks and immutable snapshots are implemented and tested. The stock service rehydrates product records in creation order and the UI can display that order. Teacher acceptance of the Queue/persistence boundary remains unresolved; there is no claim of complete academic compliance yet.

Implement a custom Java Queue with explicit front/rear tracking and node links or another explainable backing structure. A linked-node Queue is proposed. Do not claim use of a library Queue alone as the custom implementation.

| Operation | Behavior | Expected complexity for linked nodes |
|---|---|---|
| Enqueue | Append an inventory entry at rear | O(1) |
| Dequeue | Remove and return front; handle empty case | O(1) |
| Peek | Inspect front without removal | O(1) |
| Display/search | Traverse in FIFO order | O(n) |
| Update | Find by stable ID and preserve order | O(n) |
| isEmpty/size | Inspect tracked state | O(1) |

Demonstrate multiple entries, updates, traversal, successive dequeues, empty handling and a final enqueue after emptying. Show front/rear changes and actual outputs in the report.

## CRUD mapping and unresolved interpretation

Create maps to Enqueue, Read to Peek/traversal, Update to ordered search/update and FIFO Delete to Dequeue. Arbitrary product deactivation in the shop is a separate business operation; it is not presented as a standard FIFO Queue operation.

The teacher's expected interpretation of Queue as inventory storage versus a runtime structure backed by a database is unresolved. Resolve it before implementing persistence coordination. Do not substitute notification or bill queues for the required Inventory Queue. Do not add a disconnected decorative demo and claim it satisfies the inventory requirement.

Real shop history must not disappear when a queue entry is dequeued. In version 0.2.1, inventory_order persists active queue position and inventory_events records enqueue/dequeue events. The custom linked-node Queue is rehydrated in that order. Dequeue deactivates the front product and preserves stock/documents; reactivation enqueues at the rear. The Inventory Order screen exposes the named front-product confirmation. This is the chosen implementation; teacher acceptance is still to be confirmed.

## Submission evidence

- Chosen shop scenario and tool-selection reasoning.
- Custom Queue source and algorithm explanations.
- CRUD outputs with readable synthetic data.
- FIFO trace, edge cases and complexity discussion.
- Results, limitations, conclusion and recommendations.
- Complete GitHub link and Drive video link with usable access permissions.

Do not upload credentials, real balances or private shop data. Academic completion and shop release use separate gates in [Roadmap](ROADMAP.md).
