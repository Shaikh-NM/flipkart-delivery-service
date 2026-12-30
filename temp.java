import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe order and inventory management.
 *
 * Concurrency approach (no global lock):
 *  - sellers and orders live in ConcurrentHashMaps;
 *  - a Seller's pincodes and payment modes are immutable after creation;
 *  - each (seller, product) stock is an AtomicInteger, and an order reserves stock with a
 *    compare-and-set loop, so two buyers can never take the same item (no overselling)
 *    and different sellers/products never block each other.
 */
public class OrderInventoryManager {

    private static final class Seller {
        final String id;
        final Set<String> pincodes;       // never modified after construction
        final Set<String> paymentModes;   // never modified after construction
        // productId -> items in this seller's warehouse (created lazily)
        final ConcurrentHashMap<Integer, AtomicInteger> stock = new ConcurrentHashMap<>();

        Seller(String id, List<String> pincodes, List<String> paymentModes) {
            this.id = id;
            this.pincodes = Collections.unmodifiableSet(new HashSet<>(pincodes));
            this.paymentModes = Collections.unmodifiableSet(new HashSet<>(paymentModes));
        }
    }

    private static final class Order {
        final String id;
        final String destinationPincode;
        final String sellerId;
        final int productId;
        final int productCount;
        final String paymentMode;

        Order(String id, String destinationPincode, String sellerId, int productId,
              int productCount, String paymentMode) {
            this.id = id;
            this.destinationPincode = destinationPincode;
            this.sellerId = sellerId;
            this.productId = productId;
            this.productCount = productCount;
            this.paymentMode = paymentMode;
        }
    }

    private Helper04 helper;
    private int productsCount;
    private final ConcurrentHashMap<String, Seller> sellers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Order> orders = new ConcurrentHashMap<>();

    public void init(Helper04 helper, int productsCount) {
        this.helper = helper;
        this.productsCount = productsCount;
        sellers.clear();
        orders.clear();
    }

    public void createSeller(String sellerId, List<String> serviceablePincodes, List<String> paymentModes) {
        // putIfAbsent keeps the first definition if two threads race on the same id
        sellers.putIfAbsent(sellerId, new Seller(sellerId, serviceablePincodes, paymentModes));
        log("seller created: " + sellerId);
    }

    public String addInventory(int productId, String sellerId, int delta) {
        Seller seller = sellerId == null ? null : sellers.get(sellerId);
        if (seller == null || !validProduct(productId) || delta <= 0) return "invalid input";

        seller.stock.computeIfAbsent(productId, k -> new AtomicInteger()).addAndGet(delta);
        log("inventory added: product=" + productId + " seller=" + sellerId + " delta=" + delta);
        return "inventory added";
    }

    public int getInventory(int productId, String sellerId) {
        Seller seller = sellerId == null ? null : sellers.get(sellerId);
        if (seller == null || !validProduct(productId)) return 0;
        AtomicInteger stock = seller.stock.get(productId);
        return stock == null ? 0 : stock.get();
    }

    public String createOrder(String orderId, String destinationPincode, String sellerId,
                              int productId, int productCount, String paymentMode) {
        Seller seller = sellerId == null ? null : sellers.get(sellerId);
        if (seller == null || !validProduct(productId) || productCount <= 0) {
            return "insufficient product inventory";
        }

        // Cheap, lock-free checks first, in the order given by the spec.
        if (!seller.pincodes.contains(destinationPincode)) return "pincode unserviceable";
        if (!seller.paymentModes.contains(paymentMode)) return "payment mode not supported";

        // Atomically reserve the stock: retry if another thread changed it in between.
        AtomicInteger stock = seller.stock.get(productId);
        if (stock == null) return "insufficient product inventory";
        while (true) {
            int available = stock.get();
            if (available < productCount) return "insufficient product inventory";
            if (stock.compareAndSet(available, available - productCount)) break;
        }

        orders.put(orderId, new Order(orderId, destinationPincode, sellerId, productId, productCount, paymentMode));
        log("order placed: " + orderId);
        return "order placed";
    }

    private boolean validProduct(int productId) {
        return productId >= 0 && productId < productsCount;
    }

    private void log(String message) {
        if (helper != null) helper.println(message);
    }

    // ---------------- quick demo ----------------
    public static void main(String[] args) throws Exception {
        OrderInventoryManager m = new OrderInventoryManager();
        m.init(new Helper04(), 10);
        m.createSeller("seller-0", List.of("110001", "560092", "452001", "700001"), List.of("netbanking", "cash", "upi"));
        m.createSeller("seller-1", List.of("400050", "110001", "600032", "560092"), List.of("netbanking", "cash", "upi"));
        System.out.println(m.addInventory(0, "seller-1", 52));                          // inventory added
        System.out.println(m.addInventory(0, "seller-0", 32));                          // inventory added
        System.out.println(m.createOrder("order-1", "400050", "seller-1", 0, 5, "upi")); // order placed
        System.out.println(m.getInventory(0, "seller-1"));                              // 47
        System.out.println(m.createOrder("order-2", "560092", "seller-0", 0, 1, "upi")); // order placed
        System.out.println(m.getInventory(0, "seller-0"));                              // 31
        System.out.println(m.createOrder("order-3", "999999", "seller-0", 0, 1, "upi")); // pincode unserviceable
        System.out.println(m.createOrder("order-4", "560092", "seller-0", 0, 1, "credit card")); // payment mode not supported

        // Concurrency check: 200 threads each buy 1 item from a stock of 50 => exactly 50 succeed.
        m.addInventory(1, "seller-0", 50);
        AtomicInteger placed = new AtomicInteger();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            final String id = "t-" + i;
            Thread t = new Thread(() -> {
                if ("order placed".equals(m.createOrder(id, "110001", "seller-0", 1, 1, "cash"))) {
                    placed.incrementAndGet();
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) t.join();
        System.out.println("placed=" + placed.get() + " remaining=" + m.getInventory(1, "seller-0")); // placed=50 remaining=0
    }
}