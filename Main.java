public class Main{
    Map<String, Order> orders = new ConcurrentHashMap<>();
    static final class Order{
        private final String orderName;
        private final String pincode;
        private final String creationTime;
        private int durationMinutes = 0;
        
        public Order(String orderName, String pincode, String creationTime){
            this.orderName = orderName;
            this.pincode = pincode;
            this.creationTime = creationTime;
        }

        public String getOrderName(){
            return orderName;
        }
        public int getDurationMinutes(){
            return durationMinutes;
        }
        public void setDurationMinutes(int minutes){
            this.durationMinutes = minutes;
        }
    }
    public String createOrder(String orderName, String pincode, String creationTime){
        Order existingOrder = orders.get(orderName);
        if (existingOrder != null){
            return "ORDER_ALREADY_EXISTS";
        }

        Order newOrder = new Order(orderName, pincode, creationTime);
        orders.put(orderName, newOrder);
        return "ORDER_CREATED";
    }
    public String createOrderScheduled(String orderName, String pincode, String scheduledStartTime, int durationMinutes){
        if (durationMinutes <= 0){
            return "INVALID_SCHEDULE";
        }

        Order existingOrder = orders.get(orderName);
        if (existingOrder != null){
            return "ORDER_ALREADY_EXISTS";
        }

        Order newOrder = new Order(orderName, pincode, scheduledStartTime);
        newOrder.setDurationMinutes(durationMinutes);
        orders.put(orderName, newOrder);

        return "ORDER_CREATED";
    }

    Map<String, Agent> agents = new HashMap<>();
    static final class Agent{
        private final String agentName;
        private final Set<String> pincodes = new HashSet<>();

        public Agent(String agentName, String pincode){
            this.agentName = agentName;
            this.pincodes.add(pincode);
        }
    }
    public String createAgent(String agentName, String pincode){
        Agent existingAgent = agents.get(agentName);
        if (existingAgent != null){
            return "AGENT_ALREADY_EXISTS";
        }

        Agent newAgent = new Agent(agentName, pincode);
        agents.put(agentName, newAgent);
        return "AGENT_CREATED"
    }
    public String addAgentPincode(String agentName, String pincode){
        Agent existingAgent = agents.get(agentName);
        if (existingAgent == null){
            return "AGENT_NOT_FOUND";
        }

        boolean pincodeExists = existingAgent.pincodes.contains(pincode);
        if (pincodeExists){
            return "PINCODE_ALREADY_PRESENT";
        }

        existingAgent.pincodes.add(pincode);
        return "PINCODE_ADDED"
    }

    static final class OrderEntry{
        public String startTime;
        public String orderName;

        public (String startTime, String orderName){
            this.startTime = startTime;
            this.orderName = orderName;
        }
    }
    public List<String> execute(){
        PriorityQueue<OrderEntry> minHeap = new PriorityQueue<>((a, b) -> {
            if (a.creationTime == b.creationTime){
                return a.orderName.compareTo(b.orderName);
            }else{
                return a.creationTime.compareTo(b.creationTime);
            }
        });

        for (String orderName : orders.keySet()){
            Order order = orders.get(orderName);

            int startTime = order.creationTime;
            String ordername = order.getOrderName;

            minHeap.offer(new OrderEntry(startTime, orderName));
        }

        List<String> logs = new ArrayList<>();
        while (minHeap.isEmpty()){
            OrderEntry entry = minHeap.top();
            minHeap.poll();

            Order order = orders.get(entry.orderName);

            String 
        }   
        return logs;
    }
    
    public static void main(String[] args){}
}