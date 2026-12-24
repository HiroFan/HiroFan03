package com.xuecheng.media;

import com.j256.simplemagic.ContentInfo;
import com.j256.simplemagic.ContentInfoUtil;
import io.minio.*;
import io.minio.errors.*;
import io.minio.http.Method;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.io.*;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author Mr.M
 * @version 1.0
 * @description 测试minio的sdk
 * @date 2023/2/17 11:55
 */
public class MinioTest {

    MinioClient minioClient =
            MinioClient.builder()
                    .endpoint("http://192.168.100.128:9001")
                    .credentials("minioadmin", "minioadmin123")
                    .build();

    @Test
    public void test_upload() throws Exception {
        File file = new File("D:\\information\\photo\\aaa.png");
        if (!file.exists()) {
            throw new IllegalStateException("本地文件不存在: " + file.getAbsolutePath());
        }

        String name = file.getName();
        ContentInfo info = ContentInfoUtil.findExtensionMatch(
                name.substring(name.lastIndexOf('.')));
        String mimeType = info != null ? info.getMimeType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        UploadObjectArgs args = UploadObjectArgs.builder()
                .bucket("testbucket")
                .object("test/01/aaa2.png")
                .filename(file.getAbsolutePath())
                .contentType(mimeType)
                .build();
        minioClient.uploadObject(args);

        // 校验：拿对象信息
        StatObjectResponse stat = minioClient.statObject(
                StatObjectArgs.builder().bucket("testbucket").object("test/01/aaa2.png").build());
        System.out.println("上传成功 大小=" + stat.size() + " 类型=" + stat.contentType());

        // 生成一个 7 天有效的直链，粘到浏览器看能不能打开
        String url = minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket("testbucket")
                        .object("test/01/aaa2.png")
                        .expiry(7, TimeUnit.DAYS)
                        .build());
        System.out.println("直链: " + url);
    }
    //删除文件
    @Test
    public void test_delete() throws Exception {

        //RemoveObjectArgs
        RemoveObjectArgs removeObjectArgs = RemoveObjectArgs.builder().bucket("testbucket").object("test/01/aaa2.png").build();
        //删除文件
        minioClient.removeObject(removeObjectArgs);
    }
    //下载文件
    @Test
    public void test_getFile() throws Exception {
        String fileName = "aaa2.png";
        String objectName = "test/01/" + fileName;
        String dir = "D:\\HiroFan\\HiroFanWebApp\\HiroFan003\\test" + File.separator;
        String localSource = "D:\\information\\photo\\aaa.png";   // 上传时的原始文件

        File dirFile = new File(dir);
        if (!dirFile.exists()) {
            dirFile.mkdirs();
        }
        File target = new File(dirFile, fileName);

        // 1. 下载
        try (InputStream in = minioClient.getObject(GetObjectArgs.builder()
                .bucket("testbucket").object(objectName).build());
             FileOutputStream out = new FileOutputStream(target)) {
            IOUtils.copy(in, out);
        }
        System.out.println("下载到: " + target.getAbsolutePath() + " 大小=" + target.length());

        // 2. 拿远端的 etag（单次上传时 etag 就是文件 md5）
        String remoteEtag = minioClient.statObject(StatObjectArgs.builder()
                .bucket("testbucket").object(objectName).build()).etag();

        // 3. 计算下载文件的 md5
        String downloadMd5;
        try (InputStream in = new FileInputStream(target)) {
            downloadMd5 = DigestUtils.md5Hex(in);
        }

        // 4. 计算本地原始文件的 md5
        String sourceMd5;
        try (InputStream in = new FileInputStream(localSource)) {
            sourceMd5 = DigestUtils.md5Hex(in);
        }

        System.out.println("远端etag = " + remoteEtag);
        System.out.println("下载文件md5 = " + downloadMd5);
        System.out.println("本地源文件md5 = " + sourceMd5);

        if (remoteEtag.equals(downloadMd5)) {
            System.out.println("下载成功，内容与远端一致");
        } else {
            System.out.println("下载失败，内容被损坏");
        }
        if (sourceMd5.equals(downloadMd5)) {
            System.out.println("与上传前原始文件完全一致");
        }
    }


    //将分块文件上传到minio
    @Test
    public void uploadChunk() throws IOException, ServerException, InsufficientDataException, ErrorResponseException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {

        for (int i = 0; i < 48; i++) {
            //上传文件的参数信息
            UploadObjectArgs uploadObjectArgs = UploadObjectArgs.builder()
                    .bucket("testbucket")//桶
                    .filename("D:\\HiroFan\\HiroFanWebApp\\HiroFan003\\test\\chunk\\"+i) //指定本地文件路径
                    .object("chunk/"+i)//对象名 放在子目录下
                    .build();

            //上传文件
            minioClient.uploadObject(uploadObjectArgs);
            System.out.println("上传分块"+i+"成功");
        }

    }

    //调用minio接口合并分块
    @Test
    public void testMerge() throws Exception {

//        List<ComposeSource> sources = new ArrayList<>();
//        for (int i = 0; i < 30; i++) {
//            //指定分块文件的信息
//            ComposeSource composeSource = ComposeSource.builder().bucket("testbucket").object("chunk/" + i).build();
//            sources.add(composeSource);
//        }

        List<ComposeSource> sources = Stream.iterate(0, i -> ++i).limit(48).map(i -> ComposeSource.builder().bucket("testbucket").object("chunk/" + i).build()).collect(Collectors.toList());

        //指定合并后的objectName等信息
        ComposeObjectArgs composeObjectArgs = ComposeObjectArgs.builder()
                .bucket("testbucket")
                .object("merge01.mp4")
                .sources(sources)//指定源文件
                .build();
        //合并文件,
        //报错size 1048576 must be greater than 5242880，minio默认的分块文件大小为5M
        minioClient.composeObject(composeObjectArgs);

    }



    //批量清理分块文件











}
