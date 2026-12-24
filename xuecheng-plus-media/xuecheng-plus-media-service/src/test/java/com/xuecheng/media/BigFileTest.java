package com.xuecheng.media;

import org.apache.commons.codec.digest.DigestUtils;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * @author Mr.M
 * @version 1.0
 * @description 测试大文件上传方法
 * @date 2023/2/18 9:24
 */
public class BigFileTest {

    // ===== 只改这一处，两个方法共用 =====
    private static final String SOURCE = "D:\\HiroFan\\HiroFanWebApp\\HiroFan003\\test\\v1.mp4";
    private static final String CHUNK_DIR = "D:\\HiroFan\\HiroFanWebApp\\HiroFan003\\test\\chunk\\";
    private static final int CHUNK_SIZE = 1024 * 1024 * 5;

    //分块测试
    @Test
    public void testChunk() throws IOException {
        //源文件
        File sourceFile = new File(SOURCE);
        //分块文件存储路径
        File chunkFolder = new File(CHUNK_DIR);
        //目录不存在就建，里面有旧文件就清掉（不清会导致合并后 md5 不一致）
        if (!chunkFolder.exists()) {
            chunkFolder.mkdirs();
        } else {
            File[] olds = chunkFolder.listFiles();
            if (olds != null) {
                for (File old : olds) {
                    old.delete();
                }
            }
        }
        //分块文件大小
        int chunkSize = CHUNK_SIZE;
        //分块文件个数
        int chunkNum = (int) Math.ceil(sourceFile.length() * 1.0 / chunkSize);
        System.out.println("源文件大小：" + sourceFile.length() + "，分块数：" + chunkNum);

        //使用流从源文件读数据，向分块文件中写数据
        try (RandomAccessFile raf_r = new RandomAccessFile(sourceFile, "r")) {
            //缓存区
            byte[] bytes = new byte[1024];
            for (int i = 0; i < chunkNum; i++) {
                File chunkFile = new File(chunkFolder, String.valueOf(i));
                //分块文件写入流
                try (RandomAccessFile raf_rw = new RandomAccessFile(chunkFile, "rw")) {
                    int len = -1;
                    while ((len = raf_r.read(bytes)) != -1) {
                        raf_rw.write(bytes, 0, len);
                        if (chunkFile.length() >= chunkSize) {
                            break;
                        }
                    }
                }
                System.out.println("分块 " + i + " 大小：" + chunkFile.length());
            }
        }
        System.out.println("分块完成，目录：" + chunkFolder.getAbsolutePath());
    }

    //将分块进行合并
    @Test
    public void testMerge() throws IOException {
        //块文件目录
        File chunkFolder = new File(CHUNK_DIR);
        //源文件
        File sourceFile = new File(SOURCE);
        //合并后的文件
        File mergeFile = new File("D:\\HiroFan\\HiroFanWebApp\\HiroFan003\\test\\p1_merge.png");

        //取出所有分块文件（只认纯数字文件名）
        File[] files = chunkFolder.listFiles((dir, name) -> name.matches("\\d+"));
        if (files == null || files.length == 0) {
            throw new IllegalStateException("没有分块文件，先执行 testChunk：" + CHUNK_DIR);
        }
        //将数组转成list
        List<File> filesList = Arrays.asList(files);
        //对分块文件排序（按数字，不能按字符串，否则 10 会排在 1 前面）
        Collections.sort(filesList, new Comparator<File>() {
            @Override
            public int compare(File o1, File o2) {
                return Integer.parseInt(o1.getName()) - Integer.parseInt(o2.getName());
            }
        });

        //旧合并文件必须先删，否则 "rw" 会从原位置覆盖，新内容更短时残留尾部字节
        if (mergeFile.exists()) {
            mergeFile.delete();
        }

        //向合并文件写的流
        try (RandomAccessFile raf_rw = new RandomAccessFile(mergeFile, "rw")) {
            //缓存区
            byte[] bytes = new byte[1024];
            //遍历分块文件，向合并的文件写
            for (File file : filesList) {
                try (RandomAccessFile raf_r = new RandomAccessFile(file, "r")) {
                    int len = -1;
                    while ((len = raf_r.read(bytes)) != -1) {
                        raf_rw.write(bytes, 0, len);
                    }
                }
            }
        }

        //合并文件完成后对合并的文件md5校验
        String md5_merge;
        String md5_source;
        try (FileInputStream fileInputStream_merge = new FileInputStream(mergeFile);
             FileInputStream fileInputStream_source = new FileInputStream(sourceFile)) {
            md5_merge = DigestUtils.md5Hex(fileInputStream_merge);
            md5_source = DigestUtils.md5Hex(fileInputStream_source);
        }
        System.out.println("源文件 md5：" + md5_source);
        System.out.println("合并文件 md5：" + md5_merge);
        if (md5_merge.equals(md5_source)) {
            System.out.println("文件合并成功，大小：" + mergeFile.length());
        } else {
            System.out.println("文件合并失败");
        }
    }
}
