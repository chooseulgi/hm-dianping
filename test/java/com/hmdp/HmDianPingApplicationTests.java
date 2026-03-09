package com.hmdp;

import com.hmdp.entity.Shop;
import com.hmdp.service.impl.ShopServiceImpl;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisIdWorker;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.junit4.SpringRunner;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@SpringBootTest
@RunWith(SpringRunner.class)
public class HmDianPingApplicationTests {

    @Resource
    private ShopServiceImpl shopService;

    @Resource
    private CacheClient cacheClient;

    @Resource
    private RedisIdWorker redisIdWorker;

    @Resource
    private StringRedisTemplate stringRedisTemplate;


    /**
     * // 线程1（主线程）：执行 @Test 方法
     * Thread mainThread = Thread.currentThread();
     *
     * // 线程池中的工作线程：执行具体的 task
     * // 这些线程与主线程是并发执行的
     *
     * // 时间线：
     * // 时间点0: 主线程开始执行 for 循环
     * // 时间点1: 主线程提交 task1 → 工作线程1开始执行 task1
     * // 时间点2: 主线程提交 task2 → 工作线程2开始执行 task2
     * // ...
     * // 时间点n: 主线程提交完所有任务，调用 await()
     * // 时间点n+1: 工作线程执行任务，调用 countDown()
     */

    // 创建固定大小的线程池（500个线程）
    private ExecutorService es = Executors.newFixedThreadPool(500);

    @Test
    public void testIdWorker() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(300);

        Runnable task = () -> {       // Lambda表达式定义任务
            for (int i = 0; i < 100; i++) {    // 每个线程生成100个ID
                long id = redisIdWorker.nextId("order"); // 生成订单ID
                System.out.println("id = " + id);
            }
            latch.countDown();                 // 任务完成，计数器减1
        };

        long begin = System.currentTimeMillis(); // 开始时间
        for (int i = 0; i < 300; i++) {    // 这个for循环是主线程执行的！提交300个任务到线程池
            es.submit(task);              // 提交任务，线程池调度执行
        }

        latch.await();                    // 等待所有300个任务完成
        long end = System.currentTimeMillis(); // 结束时间
        System.out.println("time = " + (end-begin)); // 计算总耗时
    }

    @Test
    public void testSaveShop() throws InterruptedException {
        Shop shop = shopService.getById(1L);

        cacheClient.setWithLogicalExpire(RedisConstants.CACHE_SHOP_KEY + 1L,shop,10L, TimeUnit.SECONDS);
    }

    @Test
    public void loadShopData() {
        // 1.查询店铺信息
        List<Shop> list = shopService.list();
        // 2.把店铺分组，按照typeId分组，typeId一致的放到一个集合
        Map<Long, List<Shop>> map = list.stream().collect(Collectors.groupingBy(Shop :: getTypeId));
        // 3.分批完成写入Redis
        for (Map.Entry<Long, List<Shop>> entry : map.entrySet()) {
            // 3.1.获取类型id
            Long typeId = entry.getKey();
            String key = "shop:geo:" + typeId;
            // 3.2.获取同类型的店铺的集合
            List<Shop> value = entry.getValue();
            List<RedisGeoCommands.GeoLocation<String>> locations = new ArrayList<>(value.size());
            // 3.3.写入redis GEOADD key 经度 纬度 member
            for (Shop shop : value) {
                // stringRedisTemplate.opsForGeo().add(key, new Point(shop.getX(), shop.getY()), shop.getId().toString());
                locations.add(new RedisGeoCommands.GeoLocation<>(
                        shop.getId().toString(),
                        new Point(shop.getX(), shop.getY())));
            }

            stringRedisTemplate.opsForGeo().add(key, locations);

        }

    }
}
